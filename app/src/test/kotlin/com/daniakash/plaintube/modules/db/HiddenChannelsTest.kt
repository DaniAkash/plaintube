package com.daniakash.plaintube.modules.db

import android.content.ContentValues
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HiddenChannelsTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()

  private fun creator(id: String) = CreatorEntity(id, id, "https://www.youtube.com/channel/$id", "Sky", 1, "takeout")

  private fun video(id: String, creatorId: String, at: Long) =
    VideoEntity(id, "Title $id", publishedAt = at, creatorId = creatorId, fetchedAt = at)

  @Test
  fun aHiddenChannelLeavesFeedsSearchCountsAndRefreshUntilShownAgain() = runTest {
    val db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
    try {
      db.creators().upsert(listOf(creator("UCshown"), creator("UChidden"), creator("UCloose"), creator("UCquiet")))
      db.videos().upsert(listOf(video("shown000001", "UCshown", 3), video("hidden00001", "UChidden", 2)))
      val folder = db.createFolder("Space", now = 1)
      db.folders().addCreators(listOf(FolderCreatorEntity(folder, "UCshown"), FolderCreatorEntity(folder, "UChidden")))
      db.library().setHidden("UChidden", true)
      db.library().setHidden("UCquiet", true)

      assertEquals(listOf("UChidden", "UCquiet"), db.library().observeHidden().first().map { it.id })
      assertEquals(listOf("UCloose"), db.creators().observeUnsorted().first().map { it.id })
      assertEquals(1, db.creators().observeUnsortedCount().first())
      assertEquals(listOf("UCloose", "UCshown"), db.creators().observeFollowed().first().map { it.id })
      assertEquals(emptyList<String>(), db.creators().findByName("hidden").map { it.id })
      assertEquals(listOf("shown000001"), db.videos().idsInFolder(folder))
      assertEquals(listOf("UCshown"), db.folders().observeCreators(folder).first().map { it.id })
      val summary = db.folders().observeSummaries().first().single()
      assertEquals(1, summary.creatorCount)
      assertEquals(1, summary.videoCount)
      assertEquals(listOf("shown000001"), db.feed().search(ftsMatch("Title"), 10).map { it.video.id })
      assertEquals(setOf("UCshown", "UCloose"), db.channelChecks().due(now = 10, limit = 10).toSet())
      assertEquals(2, db.channelChecks().followedCount())

      db.library().setHidden("UChidden", false)
      assertEquals(listOf("shown000001", "hidden00001"), db.videos().idsInFolder(folder))
      assertFalse(db.creators().get("UChidden")!!.hidden)
    } finally {
      db.close()
    }
  }

  @Test
  fun upgradingToVersion4LeavesEveryChannelShown() = runTest {
    val name = "hidden-migration-test.db"
    createFromSchema(context.getDatabasePath(name), version = 3) {
      insertOrThrow(
        "creator",
        null,
        ContentValues().apply {
          put("id", "UCold")
          put("name", "Old")
          put("url", "https://www.youtube.com/channel/UCold")
          put("color", "Sky")
          put("addedAt", 1)
          put("source", "takeout")
          put("followed", 1)
        },
      )
    }
    val db =
      Room.databaseBuilder(context, PlainTubeDatabase::class.java, name)
        .addMigrations(*LibraryMigrations)
        .allowMainThreadQueries()
        .build()
    try {
      assertFalse(db.creators().get("UCold")!!.hidden)
      assertEquals(listOf("UCold"), db.creators().observeUnsorted().first().map { it.id })
    } finally {
      db.close()
    }
  }
}
