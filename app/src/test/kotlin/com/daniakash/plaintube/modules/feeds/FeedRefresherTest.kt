package com.daniakash.plaintube.modules.feeds

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeedRefresherTest {
  @get:Rule val folder = TemporaryFolder()

  private lateinit var db: PlainTubeDatabase
  private lateinit var store: DataStore<Preferences>
  private val asked = mutableListOf<String>()

  private val uploads =
    mapOf(
      "UCalpha" to
        listOf(
          FeedVideo("alpha000001", "Rockets", "UCalpha", publishedAt = 300),
          FeedVideo("alpha000002", "A quick one", "UCalpha", publishedAt = 400, isShort = true),
        ),
      "UCbeta" to listOf(FeedVideo("beta0000001", "Bread", "UCbeta", publishedAt = 200)),
    )

  private val source = ChannelVideoSource { id ->
    asked += id
    ChannelFetch.Videos(uploads[id].orEmpty())
  }

  @Before
  fun open() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
    store =
      PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
        File(folder.root, "settings.preferences_pb")
      }
  }

  @After fun close() = db.close()

  private suspend fun seed() {
    fun creator(id: String, followed: Boolean) =
      CreatorEntity(id, id.drop(2), "https://www.youtube.com/channel/$id", "Sky", 1, "takeout", followed)
    db.creators().upsert(listOf(creator("UCalpha", true), creator("UCbeta", true), creator("UChistory", false)))
    // Seen once in the history: its length came from the player and must survive a refresh.
    db.videos().upsert(listOf(VideoEntity("beta0000001", "Bread (old title)", durationSec = 95, fetchedAt = 1)))
  }

  @Test
  fun onlyFollowedCreatorsAreAskedAndShortsStayOutOfTheFeed() = runTest {
    seed()
    val refresher = feedRefresher(this, db, store, source, now = { 1_000 })
    refresher.refreshIfStale()?.join()

    assertEquals(listOf("UCalpha", "UCbeta"), asked)
    val feed = db.videos().observeFeed(limit = 10).first()
    assertEquals(listOf("alpha000001", "beta0000001"), feed.map { it.id })
    val bread = db.videos().get("beta0000001")!!
    assertEquals("Bread", bread.title)
    assertEquals(95, bread.durationSec)
    assertEquals("UCbeta", bread.creatorId)
    assertTrue(db.videos().get("alpha000002")!!.isShort)
    assertEquals(1_000L, store.appSettings().first().lastFeedRefreshAt)
    assertEquals(FeedStatus(), refresher.status.value)
  }

  @Test
  fun freshFeedsWaitUnlessTheUserPulls() = runTest {
    seed()
    store.updateSettings { it.copy(lastFeedRefreshAt = 1_000) }
    val refresher = feedRefresher(this, db, store, source, now = { 1_000 + 60_000 })
    refresher.refreshIfStale()?.join()
    assertEquals(emptyList<String>(), asked)

    refresher.refreshNow()?.join()
    assertEquals(listOf("UCalpha", "UCbeta"), asked)
  }

  @Test
  fun aRefusalShowsWhyAndHoldsOffEvenAPull() = runTest {
    seed()
    val refused = ChannelVideoSource {
      asked += it
      ChannelFetch.Refused(429)
    }
    val refresher = feedRefresher(this, db, store, refused, now = { 5_000 })
    refresher.refreshNow()?.join()
    assertEquals(FeedStatus(stopped = StopReason.Refused), refresher.status.value)
    assertNull(store.appSettings().first().lastFeedRefreshAt)

    asked.clear()
    refresher.refreshNow()?.join()
    assertEquals(emptyList<String>(), asked)
  }
}
