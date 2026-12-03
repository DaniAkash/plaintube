package com.daniakash.plaintube.modules.data

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.modules.db.FolderVideoEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.createFolder
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.db.toggleWatchLater
import com.daniakash.plaintube.testing.channelId
import com.daniakash.plaintube.testing.followedChannel
import com.daniakash.plaintube.testing.madeByUser
import com.daniakash.plaintube.testing.opened
import com.daniakash.plaintube.testing.sampleBackup
import com.daniakash.plaintube.testing.videoId
import com.daniakash.plaintube.ui.theme.FolderColor
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RestoreTest {
  private lateinit var db: PlainTubeDatabase
  private val backup = opened(sampleBackup("v2.json")).backup

  @Before
  fun open() {
    db =
      Room.inMemoryDatabaseBuilder(
          ApplicationProvider.getApplicationContext<Context>(),
          PlainTubeDatabase::class.java,
        )
        .allowMainThreadQueries()
        .build()
  }

  @After fun close() = db.close()

  /** A library that shares channels, names and videos with the sample backup. */
  private suspend fun seed() {
    db
      .creators()
      .upsert(
        listOf(
          followedChannel("fieldnotes", hidden = true).copy(name = "My Field Notes"),
          followedChannel("alphabakes").copy(followed = false),
          followedChannel("quietshop"),
        ),
      )
    db.videos().upsert(listOf(VideoEntity("weekend0001", "A title", publishedAt = 3, fetchedAt = 1)))
    val kitchen = db.createFolder("kitchen", FolderColor.Coral, now = 1)
    db.folders().addCreators(listOf(FolderCreatorEntity(kitchen, channelId("fieldnotes"))))
    db.folders().pinVideo(FolderVideoEntity(kitchen, videoId("pinned")))
    db.createFolder("Mine", FolderColor.Sky, now = 1)
    db.createPlaylist("Mine too", now = 2, videoIds = listOf(videoId("mine")))
    db.createPlaylist("weekend", now = 3, videoIds = listOf("weekend0001", videoId("mine")))
    db.toggleWatchLater("later000001")
  }

  private fun Backup.list(name: String) = playlists.single { it.name == name }.videos

  @Test
  fun theSameFileTwiceChangesNothingTheSecondTime() = runTest {
    assertFalse(db.applyRestore(backup, SameNames.Combine, now = 5).changesNothing)
    val once = db.madeByUser()
    assertEquals(listOf("Kitchen", "Code", "Code"), once.folders.map { it.name })
    assertEquals(listOf("Watch later", "Weekend", "Mix", "mix"), once.playlists.map { it.name })

    assertTrue(db.applyRestore(backup, SameNames.Combine, now = 9).changesNothing)
    assertEquals(once, db.madeByUser())
  }

  @Test
  fun combiningAddsToWhatIsHereAndChangesNothingElse() = runTest {
    seed()
    val before = db.madeByUser()
    db.applyRestore(backup, SameNames.Combine, now = 5)
    val after = db.madeByUser()

    val kitchen = after.folders.first()
    assertEquals(listOf("kitchen", "Coral"), listOf(kitchen.name, kitchen.color))
    assertEquals(listOf(channelId("alphabakes"), channelId("fieldnotes")), kitchen.creators)
    assertEquals(listOf("kitchen0001", videoId("pinned")), kitchen.pinned)
    assertEquals(listOf("kitchen", "Mine", "Code", "Code"), after.folders.map { it.name })
    assertEquals(before.folders[1], after.folders[1])

    assertEquals(listOf("later000001", "later000002"), after.list("Watch later"))
    assertEquals(listOf("weekend0001", videoId("mine"), "weekend0003", "weekend0002"), after.list("weekend"))
    assertEquals(before.list("Mine too"), after.list("Mine too"))
    assertEquals(
      listOf("Watch later", "Mine too", "weekend", "Mix", "mix"),
      after.playlists.map { it.name },
    )
    assertEquals("A title", db.videos().get("weekend0001")?.title)
  }

  @Test
  fun keepingBothLeavesWhatIsHereAsItWas() = runTest {
    seed()
    val before = db.madeByUser()
    db.applyRestore(backup, SameNames.KeepBoth, now = 5)
    val after = db.madeByUser()

    assertEquals(before.folders, after.folders.take(2))
    assertEquals(listOf("Kitchen (2)", "Code", "Code"), after.folders.drop(2).map { it.name })
    assertEquals(listOf("kitchen0001"), after.folders[2].pinned)
    assertEquals(before.list("weekend"), after.list("weekend"))
    assertEquals(listOf("weekend0003", "weekend0001", "weekend0002"), after.list("Weekend (2)"))
    assertEquals(listOf("later000001", "later000002"), after.list("Watch later"))
  }

  @Test
  fun onlyChannelsNotFollowedHereTakeHiddenFromTheFile() = runTest {
    seed()
    db.applyRestore(backup, SameNames.Combine, now = 5)
    val channels = db.creators().all().associateBy { it.id }
    val field = channels.getValue(channelId("fieldnotes"))
    assertEquals("My Field Notes", field.name)
    assertTrue(field.hidden)
    assertFalse(channels.getValue(channelId("quietshop")).hidden)
    assertTrue(channels.getValue(channelId("alphabakes")).followed)

    db.creators().delete(channelId("quietshop"))
    db.applyRestore(backup, SameNames.Combine, now = 6)
    assertTrue(db.creators().all().single { it.id == channelId("quietshop") }.hidden)
  }

  @Test
  fun theNumbersOfThePreviewAreWhatTheRestoreWrites() = runTest {
    seed()
    SameNames.entries.forEach { choice ->
      val before = db.madeByUser()
      val preview = db.previewRestore(backup, choice)
      assertEquals(before, db.madeByUser())
      assertEquals(preview, db.applyRestore(backup, choice, now = 5))
      val after = db.madeByUser()

      fun added(count: (Backup) -> Int) = count(after) - count(before)
      assertEquals(preview.newChannels.size, added { it.creators.size })
      assertEquals(preview.folders.count { it.into == null }, added { it.folders.size })
      assertEquals(preview.playlists.count { it.into == null }, added { it.playlists.size })
      assertEquals(preview.folders.sumOf { it.newChannels.size }, added { b -> b.folders.sumOf { it.creators.size } })
      assertEquals(preview.folders.sumOf { it.newVideos.size }, added { b -> b.folders.sumOf { it.pinned.size } })
      assertEquals(preview.playlists.sumOf { it.newVideos.size }, added { b -> b.playlists.sumOf { it.videos.size } })
    }
  }

  @Test
  fun aNeverNamedEmptyPlaylistHereIsNotCombinedWith() = runTest {
    db.createPlaylist("Mix", now = 2, named = false)
    val plan = db.applyRestore(backup, SameNames.KeepBoth, now = 5)
    assertEquals(0, plan.namesHere)
    assertEquals(listOf("Watch later", "Weekend", "Mix", "mix"), plan.playlists.map { it.name })
  }

  @Test
  fun aPlaylistOfFifteenThousandVideosRestoresInOrder() = runTest {
    val videos = List(15_000) { videoId("v${it}x") }
    val large =
      Backup(
        exported = "x",
        creators = emptyList(),
        folders = emptyList(),
        playlists = listOf(BackupPlaylist("Everything", videos = videos)),
      )
    db.applyRestore(opened(encodeBackup(large)).backup, SameNames.Combine, now = 5)
    assertEquals(videos, db.madeByUser().playlists.single().videos)
  }

  @Test
  fun aFailureHalfwayLeavesTheLibraryAsItWas() = runTest {
    seed()
    val before = db.madeByUser()
    db.openHelper.writableDatabase.execSQL(
      "CREATE TRIGGER fails BEFORE INSERT ON playlist_video WHEN NEW.videoId = 'mix00000002' " +
        "BEGIN SELECT RAISE(ABORT, 'disk full'); END",
    )
    assertThrows(SQLiteException::class.java) { runBlocking { db.applyRestore(backup, SameNames.Combine, now = 5) } }
    assertEquals(before, db.madeByUser())
    assertEquals(null, db.videos().get("mix00000001"))
  }
}
