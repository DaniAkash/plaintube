package com.daniakash.plaintube.modules.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.modules.db.FolderVideoEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.WATCH_LATER_ID
import com.daniakash.plaintube.modules.db.addToPlaylist
import com.daniakash.plaintube.modules.db.createFolder
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.db.toggleWatchLater
import com.daniakash.plaintube.ui.theme.FolderColor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

  private fun creator(id: String, name: String) =
    CreatorEntity(id, name, "https://www.youtube.com/channel/$id", "Sky", addedAt = 1, source = "takeout")

  private suspend fun PlainTubeDatabase.seed() {
    creators().upsert(listOf(creator("UCa", "Alpha"), creator("UCb", "Beta")))
    videos().upsert(listOf("a1aaaaaaaaa", "b1bbbbbbbbb", "b2bbbbbbbbb").map { VideoEntity(it, it, fetchedAt = 1) })
    val code = createFolder("Code", FolderColor.Sky, now = 1)
    folders().addCreators(listOf(FolderCreatorEntity(code, "UCa")))
    folders().pinVideo(FolderVideoEntity(code, "b1bbbbbbbbb"))
    val mix = createPlaylist("Mix", now = 2)
    addToPlaylist(mix, "b2bbbbbbbbb")
    addToPlaylist(mix, "a1aaaaaaaaa")
    toggleWatchLater("b1bbbbbbbbb")
  }

  private suspend fun PlainTubeDatabase.shape(): List<String> {
    val folders =
      library().folders().map { f ->
        val members = folders().observeCreators(f.id).first().map { it.id }
        val pins = library().folderVideos().filter { it.folderId == f.id }.map { it.videoId }
        "${f.name}:${f.color}:$members:$pins"
      }
    val lists = playlists().all().map { "${it.name}:${it.isWatchLater}:${playlists().videoIds(it.id)}" }
    return folders + lists + creators().all().filter { it.followed }.map { it.id }.sorted()
  }

  @Test
  fun exportThenImportIntoAnEmptyPhoneGivesBackTheSameFoldersAndPlaylists() = runTest {
    val before = database().apply { seed() }
    val text = encodeBackup(before.exportBackup(now = 1_764_590_400_000))
    val backup = decodeBackup(text)!!
    assertEquals("2025-12-01T12:00:00Z", backup.exported)

    val after = database()
    val counts = after.applyBackup(backup, now = 5)
    assertEquals(BackupCounts(creators = 2, folders = 1, playlists = 2), counts)
    assertEquals(before.shape(), after.shape())
    assertEquals(listOf("b1bbbbbbbbb"), after.playlists().videoIds(WATCH_LATER_ID))
  }

  @Test
  fun importingTwiceMergesByNameWithoutDuplicates() = runTest {
    val db = database().apply { seed() }
    val backup = db.exportBackup(now = 1)
    val shape = db.shape()
    assertEquals(BackupCounts(creators = 0, folders = 1, playlists = 2), db.applyBackup(backup, now = 9))
    assertEquals(shape, db.shape())
  }

  @Test
  fun whatCannotBeAVideoIsLeftOutOfAnImport() = runTest {
    val text =
      """{"app":"plaintube","exported":"x","creators":[],
        "folders":[{"name":"Code","color":"Sky","creators":[],"videos":["a1aaaaaaaaa","a&list=PL12"]}],
        "playlists":[{"name":"Mix","videos":["b1bbbbbbbbb&x=1","b2bbbbbbbbb","","a1aaaaaaaaa"]}]}"""
    val after = database()
    after.applyBackup(decodeBackup(text)!!, now = 5)
    assertEquals(listOf("a1aaaaaaaaa"), after.library().folderVideos().map { it.videoId })
    val mix = after.playlists().all().single { it.name == "Mix" }
    assertEquals(listOf("b2bbbbbbbbb", "a1aaaaaaaaa"), after.playlists().videoIds(mix.id))
  }

  @Test
  fun onlyPlainTubeExportsAreRead() {
    assertNull(decodeBackup("""{"app":"something-else","exported":"x","creators":[],"folders":[],"playlists":[]}"""))
    assertNull(decodeBackup("not json"))
    assertNull(decodeBackup("[]"))
  }
}
