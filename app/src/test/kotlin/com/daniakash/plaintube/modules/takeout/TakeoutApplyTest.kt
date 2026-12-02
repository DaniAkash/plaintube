package com.daniakash.plaintube.modules.takeout

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.PlaylistEntity
import com.daniakash.plaintube.modules.db.removeCreator
import com.daniakash.plaintube.testing.syntheticChannelIds
import com.daniakash.plaintube.testing.syntheticSubscriptionsCsv
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TakeoutApplyTest {
  private lateinit var db: PlainTubeDatabase
  private val ids = syntheticChannelIds(60)

  @Before
  fun open() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
  }

  @After fun close() = db.close()

  private fun summary(): TakeoutSummary {
    val base = readPicked(listOf(PickedFile("subscriptions.csv") { syntheticSubscriptionsCsv(60).byteInputStream() }))
    return base.copy(
      history =
        listOf(
          TakeoutWatch("aaaaaaaaaa1", "Rockets", ids[0], "Orbit", watchedAt = 100, ad = false),
          TakeoutWatch("aaaaaaaaaa1", "Rockets", ids[0], "Orbit", watchedAt = 300, ad = false),
          TakeoutWatch("bbbbbbbbbb1", "Bread", ids[1], "Kitchen", watchedAt = 200, ad = false),
        ),
      playlists =
        listOf(
          TakeoutPlaylist("PLx", "Things to cook", false, listOf("ccccccccc01", "ccccccccc02")),
          TakeoutPlaylist("WL", "Watch later", true, listOf("wwwwwwwww01")),
        ),
    )
  }

  @Test
  fun writesSwitchedOnCreatorsHistoryAndPlaylists() = runTest {
    val draft = draftOf(summary()).let { it.copy(picked = it.picked - ids[1]) }
    val counts = db.applyImport(draft, now = 1_000)

    assertEquals(ImportCounts(creators = 59, playlists = 2, watched = 1), counts)
    assertEquals(59, db.creators().observeFollowed().first().size)
    assertEquals(null, db.creators().get(ids[1]))
    assertEquals(coinColor(ids[0]).name, db.creators().get(ids[0])!!.color)
    assertEquals(listOf("aaaaaaaaaa1" to 300L), db.history().observe().first().map { it.videoId to it.watchedAt })
    val lists = db.playlists().all()
    assertEquals(listOf("Watch later", "Things to cook"), lists.map { it.name })
    assertEquals(listOf("wwwwwwwww01"), db.playlists().videoIds("WL"))
    assertEquals(listOf("ccccccccc01", "ccccccccc02"), db.playlists().videoIds("PLx"))
  }

  @Test
  fun importingAgainAddsOnlyWhatIsNew() = runTest {
    db.applyImport(draftOf(summary()), now = 1_000)
    db.playlists().upsert(PlaylistEntity("PLmine", "THINGS TO COOK", "local", position = 9))
    val again = db.applyImport(draftOf(summary()), now = 2_000)

    assertEquals(0, again.creators)
    assertEquals(60, db.creators().observeFollowed().first().size)
    assertEquals(listOf("ccccccccc01", "ccccccccc02"), db.playlists().videoIds("PLx"))
    assertTrue(db.playlists().videoIds("PLmine").isEmpty())
  }

  @Test
  fun aCreatorKnownOnlyFromHistoryBecomesFollowed() = runTest {
    db.creators().upsert(listOf(CreatorEntity(ids[2], "Seen once", "u", "Sky", 1, "history", followed = false)))
    db.applyImport(draftOf(summary()), now = 1_000)
    assertTrue(db.creators().get(ids[2])!!.followed)
  }

  @Test
  fun leavingHistoryOffKeepsNoWatchedMarks() = runTest {
    db.applyImport(draftOf(summary()).copy(keepHistory = false), now = 1_000)
    assertTrue(db.history().observe().first().isEmpty())
  }

  @Test
  fun aRemovedCreatorComesBackOnlyWhenSwitchedOn() = runTest {
    db.applyImport(draftOf(summary()), now = 1_000)
    db.removeCreator(ids[4])
    assertEquals(null, db.creators().get(ids[4]))

    db.applyImport(draftOf(summary()).let { it.copy(picked = it.picked - ids[4]) }, now = 2_000)
    assertEquals(null, db.creators().get(ids[4]))

    db.applyImport(draftOf(summary()), now = 3_000)
    assertTrue(db.creators().get(ids[4])!!.followed)
  }
}
