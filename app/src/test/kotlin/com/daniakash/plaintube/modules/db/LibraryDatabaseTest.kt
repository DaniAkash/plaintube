package com.daniakash.plaintube.modules.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryDatabaseTest {
  private lateinit var db: PlainTubeDatabase

  @Before
  fun open() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
  }

  @After fun close() = db.close()

  private fun creator(id: String, name: String, followed: Boolean = true) =
    CreatorEntity(id, name, "https://www.youtube.com/channel/$id", "Sky", addedAt = 1, source = "takeout", followed)

  private fun video(id: String, title: String, creatorId: String?, at: Long?, short: Boolean = false) =
    VideoEntity(id, title, publishedAt = at, creatorId = creatorId, isShort = short, fetchedAt = 1)

  private suspend fun seed() {
    db.creators().upsert(listOf(creator("UCa", "Alpha"), creator("UCb", "Beta"), creator("UCh", "History", false)))
    db
      .videos()
      .upsert(
        listOf(
          video("a1aaaaaaaaa", "Rockets and orbits", "UCa", at = 300),
          video("a2aaaaaaaaa", "Bread at home", "UCa", at = 100),
          video("b1bbbbbbbbb", "Orbital mechanics for cooks", "UCb", at = 200),
          video("b2bbbbbbbbb", "A short", "UCb", at = 400, short = true),
          video("h1hhhhhhhhh", "Seen once", "UCh", at = 500),
        ),
      )
  }

  @Test
  fun feedIsNewestFirstAcrossFollowedCreatorsWithoutShorts() = runTest {
    seed()
    val feed = db.videos().observeFeed(limit = 50).first()
    assertEquals(listOf("a1aaaaaaaaa", "b1bbbbbbbbb", "a2aaaaaaaaa"), feed.map { it.id })
  }

  @Test
  fun foldersHoldCreatorsAndPinnedVideosAndDeletingKeepsCreators() = runTest {
    seed()
    val folders = db.folders()
    val id = folders.insert(FolderEntity(name = "Curiosity", color = "Sky", position = 0, createdAt = 1))
    folders.addCreators(listOf(FolderCreatorEntity(id, "UCa"), FolderCreatorEntity(id, "UCa")))
    folders.pinVideo(FolderVideoEntity(id, "b1bbbbbbbbb"))

    folders.observeSummaries().test {
      val summary = awaitItem().single()
      assertEquals("Curiosity", summary.folder.name)
      assertEquals(1, summary.creatorCount)
      assertEquals(3, summary.videoCount)
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(listOf("a1aaaaaaaaa", "b1bbbbbbbbb", "a2aaaaaaaaa"), folders.observeVideos(id).first().map { it.id })
    assertEquals(listOf("Beta"), db.creators().observeUnsorted().first().map { it.name })

    folders.delete(id)
    assertTrue(folders.observeSummaries().first().isEmpty())
    assertEquals(listOf("Alpha", "Beta"), db.creators().observeFollowed().first().map { it.name })
  }

  @Test
  fun playlistsKeepOrderAndNeverHoldDuplicates() = runTest {
    seed()
    db.playlists().upsert(PlaylistEntity("WL", "Watch later", "takeout", isWatchLater = true, position = 0))
    db.addToPlaylist("WL", "a1aaaaaaaaa")
    db.addToPlaylist("WL", "b1bbbbbbbbb")
    db.addToPlaylist("WL", "a1aaaaaaaaa")
    assertEquals(listOf("a1aaaaaaaaa", "b1bbbbbbbbb"), db.playlists().videoIds("WL"))

    db.reorderPlaylist("WL", listOf("b1bbbbbbbbb", "a1aaaaaaaaa"))
    assertEquals(
      listOf("Orbital mechanics for cooks", "Rockets and orbits"),
      db.feed().observePlaylist("WL").first().map { it.video.title },
    )

    db.removeFromPlaylist("WL", "b1bbbbbbbbb")
    assertEquals(listOf("a1aaaaaaaaa"), db.playlists().videoIds("WL"))
  }

  @Test
  fun historyIsNewestFirstAndClearingKeepsPlaylists() = runTest {
    seed()
    db.playlists().upsert(PlaylistEntity("PL1", "Mix", "local", position = 1))
    db.addToPlaylist("PL1", "a2aaaaaaaaa")
    db.history().record(listOf(WatchHistoryEntity("a2aaaaaaaaa", 10), WatchHistoryEntity("gone0000000", 20)))
    db.history().record(listOf(WatchHistoryEntity("a2aaaaaaaaa", 30)))

    val rows = db.history().observe().first()
    assertEquals(listOf("a2aaaaaaaaa", "gone0000000"), rows.map { it.videoId })
    assertEquals("Bread at home", rows.first().title)
    assertNull(rows.last().title)

    db.history().clear()
    assertTrue(db.history().observe().first().isEmpty())
    assertEquals(listOf("a2aaaaaaaaa"), db.playlists().videoIds("PL1"))
  }

  @Test
  fun progressIsSavedAndCleared() = runTest {
    db.history().saveProgress(PlaybackProgressEntity("a1aaaaaaaaa", positionSec = 95, updatedAt = 1))
    assertEquals(95, db.history().progress("a1aaaaaaaaa")?.positionSec)
    db.history().clearProgress("a1aaaaaaaaa")
    assertNull(db.history().progress("a1aaaaaaaaa"))
  }

  @Test
  fun searchMatchesTitleWordPrefixes() = runTest {
    seed()
    assertEquals(listOf("a1aaaaaaaaa", "b1bbbbbbbbb"), db.videos().search(ftsMatch("orbit")).map { it.id })
    assertEquals(listOf("b1bbbbbbbbb"), db.videos().search(ftsMatch("Orbital, COOKS!")).map { it.id })
    assertTrue(db.videos().search(ftsMatch("submarine")).isEmpty())
    assertEquals(listOf("Beta"), db.creators().findByName("bet").map { it.name })
  }

  @Test
  fun watchLaterIsMadeOnFirstUseAndTogglesAVideo() = runTest {
    seed()
    assertNull(db.playlists().watchLater())
    assertTrue(db.toggleWatchLater("a1aaaaaaaaa"))
    assertTrue(db.toggleWatchLater("b1bbbbbbbbb"))
    assertEquals(listOf("a1aaaaaaaaa", "b1bbbbbbbbb"), db.playlists().videoIds(WATCH_LATER_ID))
    db.playlists().observeInWatchLater("a1aaaaaaaaa").test { assertTrue(awaitItem()) }

    assertEquals(false, db.toggleWatchLater("a1aaaaaaaaa"))
    assertEquals(listOf("b1bbbbbbbbb"), db.playlists().videoIds(WATCH_LATER_ID))
    val summary = db.playlists().observeSummaries().first().single()
    assertEquals("Watch later" to 1, summary.playlist.name to summary.videoCount)
  }

  @Test
  fun newPlaylistsAreNumberedKeepNoDuplicatesAndMoveOnePlaceAtATime() = runTest {
    seed()
    db.ensureWatchLater()
    assertEquals("Playlist 1", newPlaylistName(db.playlists().all()))
    val id = db.createPlaylist("Playlist 1", now = 5, named = false)
    assertEquals("Playlist 2", newPlaylistName(db.playlists().all()))
    assertTrue(db.togglePlaylistVideo(id, "a1aaaaaaaaa"))
    db.addToPlaylist(id, "b1bbbbbbbbb")
    db.addToPlaylist(id, "a1aaaaaaaaa")
    assertEquals(listOf("a1aaaaaaaaa", "b1bbbbbbbbb"), db.playlists().videoIds(id))
    db.movePlaylistVideo(id, index = 1, delta = -1)
    assertEquals(listOf("b1bbbbbbbbb", "a1aaaaaaaaa"), db.playlists().videoIds(id))

    db.renamePlaylist(id, "  ")
    assertEquals("Untitled playlist" to true, db.playlists().get(id)!!.let { it.name to it.named })
  }

  @Test
  fun moveItemStaysPutAtEitherEnd() {
    val ids = listOf("a", "b", "c")
    assertEquals(listOf("b", "a", "c"), moveItem(ids, 0, 1))
    assertEquals(listOf("a", "c", "b"), moveItem(ids, 2, -1))
    assertEquals(ids, moveItem(ids, 0, -1))
    assertEquals(ids, moveItem(ids, 2, 1))
  }
}
