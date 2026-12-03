package com.daniakash.plaintube.modules.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.modules.db.FolderVideoEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.WATCH_LATER_ID
import com.daniakash.plaintube.modules.db.createFolder
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.db.reorderFolders
import com.daniakash.plaintube.modules.db.toggleWatchLater
import com.daniakash.plaintube.testing.channelId
import com.daniakash.plaintube.testing.followedChannel
import com.daniakash.plaintube.testing.madeByUser
import com.daniakash.plaintube.testing.opened
import com.daniakash.plaintube.testing.sampleBackup
import com.daniakash.plaintube.testing.videoId
import com.daniakash.plaintube.ui.theme.FolderColor
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupTest {
  private val context by lazy { ApplicationProvider.getApplicationContext<Context>() }
  private val databases = mutableListOf<PlainTubeDatabase>()

  private fun database(): PlainTubeDatabase =
    Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build().also {
      databases += it
    }

  @After fun close() = databases.forEach { it.close() }

  private suspend fun PlainTubeDatabase.seed() {
    creators()
      .upsert(listOf(followedChannel("alpha"), followedChannel("beta"), followedChannel("quiet", hidden = true)))
    videos().upsert(listOf("a1", "b1", "b2").map { VideoEntity(videoId(it), "Title of $it", fetchedAt = 1) })
    val code = createFolder("Code", FolderColor.Sage, now = 1)
    folders().addCreators(listOf(FolderCreatorEntity(code, channelId("alpha"))))
    folders().pinVideo(FolderVideoEntity(code, videoId("b1")))
    val calm = createFolder("Calm", FolderColor.Blush, now = 1)
    folders().addCreators(listOf(FolderCreatorEntity(calm, channelId("quiet"))))
    reorderFolders(listOf(calm, code))
    createPlaylist("Mix", now = 2, videoIds = listOf(videoId("b2"), videoId("a1")))
    toggleWatchLater(videoId("b1"))
  }

  @Test
  fun aBackupBringsEverythingBackIntoAnEmptyApp() = runTest {
    val before = database().apply { seed() }
    val text = encodeBackup(before.exportBackup(now = 1_764_590_400_000))
    val backup = opened(text).backup
    assertEquals("2025-12-01T12:00:00Z", backup.exported)
    assertFalse("Title of" in text)

    val after = database()
    after.applyBackup(backup, now = 5)
    assertEquals(before.madeByUser(), after.madeByUser())
    assertEquals(listOf(channelId("quiet")), after.creators().all().filter { it.hidden }.map { it.id })
    assertEquals(listOf(videoId("b1")), after.playlists().videoIds(WATCH_LATER_ID))
  }

  @Test
  fun aNewPlaylistNeverNamedOrFilledIsNotInTheFile() = runTest {
    val db = database().apply { seed() }
    db.createPlaylist("Playlist 2", now = 3, named = false)
    db.createPlaylist("Playlist 3", now = 4, named = false, videoIds = listOf(videoId("a1")))
    db.createPlaylist("Empty but named", now = 5)
    val names = db.exportBackup(now = 1).playlists.map { it.name }
    assertEquals(listOf("Watch later", "Mix", "Playlist 3", "Empty but named"), names)
  }

  @Test
  fun aVersionOneFileRestoresAsItAlwaysDid() = runTest {
    val backup = opened(sampleBackup("v1.json")).backup
    val db = database()
    db.applyBackup(backup, now = 5)
    assertEquals(
      backup.copy(
        exported = "",
        version = 2,
        folders = backup.folders.map { it.copy(creators = it.creators.sorted()) },
      ),
      db.madeByUser(),
    )
  }

  @Test
  fun importingTwiceMergesByNameWithoutDuplicates() = runTest {
    val db = database().apply { seed() }
    val backup = db.exportBackup(now = 1)
    val before = db.madeByUser()
    assertEquals(BackupCounts(creators = 0, folders = 2, playlists = 2), db.applyBackup(backup, now = 9))
    assertEquals(before, db.madeByUser())
  }
}
