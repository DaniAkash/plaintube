package com.daniakash.plaintube.modules.feeds

import android.content.Context
import androidx.room.InvalidationTracker
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.CheckStatus
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import java.util.Collections
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeedStoreTest {
  private lateinit var db: PlainTubeDatabase
  private val day = 24L * 60 * 60 * 1000
  private val notified = Collections.synchronizedList(mutableListOf<Set<String>>())

  // Room tells observers about changes after the transaction, off this thread; a write to the folder table afterwards
  // marks the point by which any change to the video table has been announced.
  private val counter =
    object : InvalidationTracker.Observer(arrayOf("video", "folder")) {
      override fun onInvalidated(tables: Set<String>) {
        notified += tables
      }
    }

  @Before
  fun open() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
  }

  @After fun close() = db.close()

  private fun upload(n: Int, channel: String = "UCalpha") =
    FeedVideo(
      "${channel.takeLast(5)}vid${n.toString().padStart(3, '0')}",
      "Upload $n",
      channel,
      publishedAt = n * 1_000L,
    )

  private suspend fun seed(vararg ids: String) =
    db.creators().upsert(ids.map { CreatorEntity(it, it, "https://www.youtube.com/channel/$it", "Sky", 1, "takeout") })

  /** Saves [results] and says whether Room told observers of the video table that it changed. */
  private suspend fun videoChangedBy(results: List<ChannelResult>, now: Long): Boolean {
    awaitMarker()
    notified.clear()
    db.recordChecks(results, now, Random(1))
    awaitMarker()
    return synchronized(notified) { notified.any { "video" in it } }
  }

  private suspend fun awaitMarker() {
    val marked = notified.size
    db.folders().insert(FolderEntity(name = "marker", color = "Sky", position = 0, createdAt = 0))
    withContext(Dispatchers.Default) {
      withTimeout(5_000) { while (synchronized(notified) { notified.drop(marked).none { "folder" in it } }) delay(10) }
    }
  }

  @Test
  fun anUnchangedFeedWritesNoVideosAndWakesNoVideoObserver() = runTest {
    seed("UCalpha", "UCbeta")
    db.invalidationTracker.addObserver(counter)
    val alpha = ChannelResult("UCalpha", ChannelFetch.Videos((1..15).map { upload(it) }))
    val beta = ChannelResult("UCbeta", ChannelFetch.Videos((1..15).map { upload(it, "UCbeta") }))
    assertEquals(true, videoChangedBy(listOf(alpha, beta), now = day))
    assertEquals(30, db.videos().getAll((1..15).map { upload(it).id } + (1..15).map { upload(it, "UCbeta").id }).size)

    assertEquals("a re-read with nothing new", false, videoChangedBy(listOf(alpha, beta), now = 2 * day))
    assertEquals(day, db.videos().get(upload(1).id)!!.fetchedAt)
    val check = db.channelChecks().get("UCalpha")!!
    assertEquals(CheckStatus.Unchanged, check.lastStatus)
    assertEquals(2 * day, check.lastSuccessAt)
  }

  @Test
  fun aChangedFeedWritesOnlyTheNewUploadInOneTransaction() = runTest {
    seed("UCalpha", "UCbeta")
    db.invalidationTracker.addObserver(counter)
    val before = (1..15).map { upload(it) }
    db.recordChecks(listOf(ChannelResult("UCalpha", ChannelFetch.Videos(before))), now = day)

    val after = (2..16).map { upload(it) }
    val beta = ChannelResult("UCbeta", ChannelFetch.Videos(listOf(upload(1, "UCbeta"))))
    val counts = db.recordChecks(listOf(ChannelResult("UCalpha", ChannelFetch.Videos(after)), beta), now = 2 * day)

    assertEquals(SaveCounts(checks = 2, videos = 2, unchanged = 0), counts)
    assertEquals(day, db.videos().get(upload(2).id)!!.fetchedAt)
    assertEquals(2 * day, db.videos().get(upload(16).id)!!.fetchedAt)
    assertEquals(CheckStatus.Ok, db.channelChecks().get("UCalpha")!!.lastStatus)
    assertEquals(16_000L, db.channelChecks().get("UCalpha")!!.newestVideoAt)
  }

  @Test
  fun aFeedReadLongAgoIsComparedAgainRatherThanTrusted() = runTest {
    seed("UCalpha")
    val feed = ChannelFetch.Videos((1..3).map { upload(it) })
    db.recordChecks(listOf(ChannelResult("UCalpha", feed)), now = day)
    // As the 30-day rule leaves a saved video whose details went stale.
    db.videos().upsert(listOf(db.videos().get(upload(1).id)!!.copy(title = "", publishedAt = null)))

    db.recordChecks(listOf(ChannelResult("UCalpha", feed)), now = 40 * day)

    assertEquals("Upload 1", db.videos().get(upload(1).id)!!.title)
  }

  @Test
  fun theFingerprintFollowsWhatTheFeedLists() {
    val feed = (1..3).map { upload(it) }
    assertEquals(feedHash(feed), feedHash(feed.map { it.copy() }))
    assertEquals(false, feedHash(feed) == feedHash(feed.reversed()))
    assertEquals(
      false,
      feedHash(feed) == feedHash(feed.mapIndexed { i, v -> if (i == 0) v.copy(title = "New") else v }),
    )
    assertEquals(
      false,
      feedHash(feed) == feedHash(feed.mapIndexed { i, v -> if (i == 0) v.copy(isShort = true) else v }),
    )
  }
}
