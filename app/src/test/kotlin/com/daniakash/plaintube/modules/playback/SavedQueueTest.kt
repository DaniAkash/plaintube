package com.daniakash.plaintube.modules.playback

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.RunningTime
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.removeCreator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedQueueTest {
  private lateinit var db: PlainTubeDatabase
  private val six = PlayQueue(listOf("a", "b", "c", "d", "e", "f"), index = 3, folderId = 7, played = setOf("a", "c"))

  @Before
  fun open() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db =
      Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryExecutor(Runnable::run)
        .setTransactionExecutor(Runnable::run)
        .build()
  }

  @After fun close() = db.close()

  /** The queue as a newly started app finds it. */
  private fun TestScope.restarted(): SavedQueue =
    savedQueue(backgroundScope, db).also {
      it.whenLoaded {}
      testScheduler.runCurrent()
    }

  private fun TestScope.change(saved: SavedQueue, queue: PlayQueue?) {
    saved.set(queue)
    assertEquals("the app sees it at once", queue, saved.queue.value)
    testScheduler.runCurrent()
  }

  @Test
  fun everyChangeIsThereAfterARestartExactlyAsItWas() = runTest {
    val saved = restarted()
    assertNull(saved.queue.value)
    val steps =
      listOf(
        six,
        six.afterEnded(),
        six.addNext(listOf("x")),
        six.addLast(listOf("a", "y")),
        six.move("f", 0)!!,
        six.remove("b")!!,
        six.jumpTo(5)!!.afterEnded(),
        six.fromStart(),
      )
    steps.forEach { queue ->
      change(saved, queue)
      assertEquals(queue, restarted().queue.value)
    }
    change(saved, null)
    assertNull(restarted().queue.value)
  }

  @Test
  fun aBurstOfChangesEndsWithTheLastOne() = runTest {
    val saved = restarted()
    var queue = six
    repeat(40) {
      queue = queue.addLast(listOf("v$it"))
      saved.set(queue)
    }
    testScheduler.runCurrent()
    assertEquals(queue, restarted().queue.value)
  }

  @Test
  fun aTapBeforeTheSavedQueueIsReadWaitsForIt() = runTest {
    change(restarted(), six)

    val fresh = savedQueue(backgroundScope, db)
    fresh.whenLoaded { fresh.set(fresh.queue.value!!.addLast(listOf("tapped"))) }
    testScheduler.runCurrent()

    assertEquals(six.ids + "tapped", fresh.queue.value?.ids)
    assertEquals(six.ids + "tapped", restarted().queue.value?.ids)
  }

  @Test
  fun oneVideoIsNotAQueueAndIsNotKept() = runTest {
    val saved = restarted()
    change(saved, six)
    change(saved, six.cleared())
    assertNull(restarted().queue.value)
  }

  @Test
  fun theTimeUpNextCountsOnlyWhatFollowsAndIsKnown() = runTest {
    fun video(id: String, seconds: Int?) = VideoEntity(id, id, durationSec = seconds, fetchedAt = 1)
    db.videos().upsert(listOf(video("a", 10), video("b", 20), video("c", 30), video("d", 0), video("e", null)))
    change(restarted(), PlayQueue(listOf("a", "b", "c", "d", "e")))

    assertEquals(RunningTime(known = 2, seconds = 50), db.queue.observeAhead("a").first())
    assertEquals(RunningTime(known = 0, seconds = null), db.queue.observeAhead("e").first())
    assertEquals(RunningTime(known = 0, seconds = null), db.queue.observeAhead("gone").first())
  }

  @Test
  fun queuedVideosOutliveTheirChannelBeingHiddenOrRemoved() = runTest {
    db.creators().upsert(listOf(CreatorEntity("UCa", "Alpha", "", "Sky", 1, "takeout")))
    db.videos().upsert(listOf("a", "b", "z").map { VideoEntity(it, "Video $it", creatorId = "UCa", fetchedAt = 1) })
    val saved = restarted()
    change(saved, PlayQueue(listOf("a", "b", "unknown")))

    db.library().setHidden("UCa", true)
    db.removeCreator("UCa")

    assertNull("only the video nothing keeps is gone", db.videos().get("z"))
    assertEquals(listOf("Video a", "Video b"), db.feed().observeRows(listOf("a", "b")).first().map { it.video.title })
    assertEquals(listOf("a", "b", "unknown"), restarted().queue.value?.ids)
    assertNotNull(db.videos().get("a"))
  }
}
