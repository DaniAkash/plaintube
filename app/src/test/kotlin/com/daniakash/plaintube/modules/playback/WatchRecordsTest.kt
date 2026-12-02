package com.daniakash.plaintube.modules.playback

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WatchRecordsTest {
  private lateinit var db: PlainTubeDatabase

  @Before
  fun open() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
  }

  @After fun close() = db.close()

  @Test
  fun watchingWritesHistoryProgressAndTheLengthThePlayerReports() = runTest {
    db.creators().upsert(listOf(CreatorEntity("UCa", "Alpha", "", "Sky", 1, "takeout")))
    db.videos().upsert(listOf(VideoEntity("a1aaaaaaaaa", "Rockets", publishedAt = 1, creatorId = "UCa", fetchedAt = 1)))

    db.recordWatch("a1aaaaaaaaa", now = 100)
    db.fillDuration("a1aaaaaaaaa", 600)
    db.saveProgress("a1aaaaaaaaa", 312, now = 130)

    assertEquals(listOf("a1aaaaaaaaa"), db.history().observe().first().map { it.videoId })
    assertEquals(600, db.videos().get("a1aaaaaaaaa")!!.durationSec)
    assertEquals(312, db.resumePoint("a1aaaaaaaaa"))
    assertEquals(listOf("a1aaaaaaaaa"), db.homeFeed().continueUnsorted(4).first().map { it.video.id })

    db.finishProgress("a1aaaaaaaaa")
    assertEquals(0, db.resumePoint("a1aaaaaaaaa"))
    assertEquals(emptyList<String>(), db.homeFeed().continueUnsorted(4).first().map { it.video.id })
  }
}
