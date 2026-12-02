package com.daniakash.plaintube.modules.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ObserveTest {
  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun aBurstOfWritesBecomesOneUpdateAfterTheFirstResult() = runTest {
    val results = MutableSharedFlow<Int>()
    val seen = mutableListOf<Int>()
    backgroundScope.launch { results.settled(1_000).collect { seen += it } }
    runCurrent()

    results.emit(1)
    runCurrent()
    assertEquals("the first result is shown at once", listOf(1), seen)

    listOf(1, 2, 3, 3, 4).forEach {
      results.emit(it)
      advanceTimeBy(200)
    }
    assertEquals(listOf(1), seen)
    advanceTimeBy(1_100)
    assertEquals(listOf(1, 4), seen)

    results.emit(4)
    advanceTimeBy(2_000)
    assertEquals("an unchanged result is not emitted again", listOf(1, 4), seen)
  }

  @Test
  fun folderCountsHoldEachVideoOnce() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
    try {
      fun creator(id: String) = CreatorEntity(id, id, "https://www.youtube.com/channel/$id", "Sky", 1, "takeout")
      fun video(id: String, by: String?, short: Boolean = false) =
        VideoEntity(id, "Title $id", publishedAt = 1, creatorId = by, isShort = short, fetchedAt = 1)
      db.creators().upsert(listOf(creator("UCin"), creator("UCout")))
      db
        .videos()
        .upsert(listOf(video("in000000001", "UCin"), video("in000000002", "UCin"), video("in000000003", "UCin", true)))
      db.videos().upsert(listOf(video("out00000001", "UCout"), video("loose000001", null)))
      val folder = db.folders().insert(FolderEntity(name = "Mixed", color = "Sky", position = 0, createdAt = 1))
      db.folders().addCreators(listOf(FolderCreatorEntity(folder, "UCin")))
      // Pinned: one by a creator outside the folder, one with no creator, and one already counted through its creator.
      listOf("out00000001", "loose000001", "in000000001").forEach {
        db.folders().pinVideo(FolderVideoEntity(folder, it))
      }

      val summary = db.folderSummaries().first().single()
      assertEquals(1, summary.creatorCount)
      assertEquals(4, summary.videoCount)
    } finally {
      db.close()
    }
  }
}
