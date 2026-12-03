package com.daniakash.plaintube.modules.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.ui.format.shortDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedPlaylistsTest {
  private lateinit var db: PlainTubeDatabase
  private val now = 1_796_000_000_000
  private val today = shortDate(now)

  @Before
  fun open() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
    val names = listOf("Alpha", "Beta", "Gamma")
    db.creators().upsert(names.map { CreatorEntity("UC$it", it, "", "Sky", 1, "takeout") })
    val videos = listOf("a" to "Alpha", "b" to "Alpha", "c" to "Beta", "d" to "Gamma")
    db.videos().upsert(videos.map { (id, name) -> VideoEntity(id, id, creatorId = "UC$name", fetchedAt = 1) })
    db.videos().upsert(listOf(VideoEntity("x", "x", fetchedAt = 1)))
    val evening = db.createFolder("Evening", now = 1)
    db.folders().addCreators(names.take(2).map { FolderCreatorEntity(evening, "UC$it") })
  }

  @After fun close() = db.close()

  private suspend fun save(vararg ids: String) = db.saveAsPlaylist(ids.toList(), now)

  @Test
  fun theNameIsTheSharedChannelOrFolderAndTheDate() = runBlocking {
    assertEquals("Alpha, $today", save("a", "b").name)
    assertEquals("Evening, $today", save("a", "c").name)
    assertEquals("Queue, $today", save("a", "d").name)
    assertEquals("no channel to share", "Queue, $today (2)", save("a", "x").name)
  }

  @Test
  fun theOrderIsKeptAndTheSameQueueIsNotSavedTwice() = runBlocking {
    val first = save("b", "a", "c")
    assertTrue(first.isNew)
    assertEquals(listOf("b", "a", "c"), db.playlists().videoIds(first.id))

    assertEquals(first.copy(isNew = false), save("b", "a", "c"))
    db.renamePlaylist(first.id, "Road trip")
    assertEquals(first.copy(name = "Road trip", isNew = false), save("b", "a", "c"))
    assertEquals(1, db.playlists().all().size)

    assertTrue("another order is another playlist", save("a", "b", "c").isNew)
    db.removeFromPlaylist(first.id, "a")
    assertTrue("the saved one was changed since", save("b", "a", "c").isNew)
  }

  @Test
  fun watchLaterIsNeverTheSavedQueue() = runBlocking {
    db.toggleWatchLater("a")
    db.toggleWatchLater("b")
    val saved = save("a", "b")
    assertTrue(saved.isNew)
    assertFalse(saved.id == db.playlists().watchLater()?.id)
  }

  @Test
  fun aLongQueueIsSavedWhole() = runBlocking {
    val many = (1..2_500).map { VideoEntity("v$it", "v$it", creatorId = "UCBeta", fetchedAt = 1) }
    db.videos().upsert(many)
    val saved = db.saveAsPlaylist(many.map { it.id }, now)
    assertEquals("Beta, $today", saved.name)
    assertEquals(many.map { it.id }, db.playlists().videoIds(saved.id))
  }

  @Test
  fun namesFitACoverAndAreNeverTaken() {
    assertEquals("Queue, Dec 2", playlistName("Queue", "Dec 2", emptyList()))
    assertEquals("Queue, Dec 2 (3)", playlistName("Queue", "Dec 2", listOf("queue, dec 2", "Queue, Dec 2 (2)")))
    val long = playlistName("A channel with a name that does not end", "Dec 2", emptyList())
    assertEquals(PLAYLIST_NAME_MAX, long.length)
    assertTrue(long.endsWith(", Dec 2"))
  }
}
