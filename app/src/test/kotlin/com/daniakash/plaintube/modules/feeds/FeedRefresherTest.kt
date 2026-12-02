package com.daniakash.plaintube.modules.feeds

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.ChannelCheckEntity
import com.daniakash.plaintube.modules.db.CheckStatus
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeedRefresherTest {
  private lateinit var db: PlainTubeDatabase
  private val asked = mutableListOf<String>()
  private val hour = 60L * 60 * 1000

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
    synchronized(asked) { asked += id }
    ChannelFetch.Videos(uploads[id].orEmpty())
  }

  @Before
  fun open() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, PlainTubeDatabase::class.java).allowMainThreadQueries().build()
  }

  @After fun close() = db.close()

  private fun creator(id: String, followed: Boolean = true, addedAt: Long = 1) =
    CreatorEntity(id, id.drop(2), "https://www.youtube.com/channel/$id", "Sky", addedAt, "takeout", followed)

  private suspend fun seed() {
    db.creators().upsert(listOf(creator("UCalpha"), creator("UCbeta"), creator("UChistory", followed = false)))
    // Seen once in the history: its length came from the player and must survive a refresh.
    db.videos().upsert(listOf(VideoEntity("beta0000001", "Bread (old title)", durationSec = 95, fetchedAt = 1)))
  }

  private fun many(count: Int) = (0 until count).map { "UCmany${it.toString().padStart(4, '0')}" }

  @Test
  fun onlyFollowedCreatorsAreAskedAndEachKeepsItsOwnCheck() = runTest {
    seed()
    val refresher = feedRefresher(this, db, source, now = { 1_000 })
    refresher.refreshIfStale()?.join()

    assertEquals(setOf("UCalpha", "UCbeta"), asked.toSet())
    val feed = db.videos().observeFeed(limit = 10).first()
    assertEquals(listOf("alpha000001", "beta0000001"), feed.map { it.id })
    val bread = db.videos().get("beta0000001")!!
    assertEquals("Bread", bread.title)
    assertEquals(95, bread.durationSec)
    assertTrue(db.videos().get("alpha000002")!!.isShort)
    val alpha = db.channelChecks().get("UCalpha")!!
    assertEquals(CheckStatus.Ok, alpha.lastStatus)
    assertEquals(1_000L, alpha.lastSuccessAt)
    assertEquals(400L, alpha.newestVideoAt)
    assertTrue(
      "a creator who uploaded today is checked again in about 6 hours",
      alpha.nextDueAt - 1_000 in (5.4 * hour).toLong()..(6.6 * hour).toLong(),
    )
    assertEquals(null, db.channelChecks().get("UChistory"))
    assertEquals(FeedStatus(), refresher.status.value)
  }

  @Test
  fun checkedChannelsWaitUntilTheyAreDueAgain() = runTest {
    seed()
    var now = 1_000L
    val refresher = feedRefresher(this, db, source, now = { now })
    refresher.refreshIfStale()?.join()
    asked.clear()

    now += hour
    refresher.refreshIfStale()?.join()
    assertEquals(emptyList<String>(), asked)

    now += 6 * hour
    refresher.refreshIfStale()?.join()
    assertEquals(setOf("UCalpha", "UCbeta"), asked.toSet())
  }

  @Test
  fun aPullWithinFifteenMinutesChecksNothingAlreadyChecked() = runTest {
    seed()
    var now = 1_000L
    val refresher = feedRefresher(this, db, source, now = { now })
    refresher.refreshIfStale()?.join()
    asked.clear()

    now += 10 * 60 * 1000
    refresher.refreshNow()?.join()
    assertEquals(emptyList<String>(), asked)

    now += 6 * 60 * 1000
    refresher.refreshNow()?.join()
    assertEquals(setOf("UCalpha", "UCbeta"), asked.toSet())
  }

  @Test
  fun anInterruptedRefreshCarriesOnWithOnlyWhatIsStillDue() = runTest {
    db.creators().upsert(many(20).mapIndexed { i, id -> creator(id, addedAt = i.toLong()) })
    val sixthAsked = CompletableDeferred<Unit>()
    val firstAsked = mutableListOf<String>()
    val stalls = ChannelVideoSource { id ->
      val n =
        synchronized(firstAsked) {
          firstAsked += id
          firstAsked.size
        }
      if (n >= 6) {
        sixthAsked.complete(Unit)
        awaitCancellation()
      }
      ChannelFetch.Videos(emptyList())
    }
    val first = feedRefresher(this, db, stalls, now = { 1_000 })
    val job = first.refreshIfStale()!!
    sixthAsked.await()
    first.pause()
    job.join()
    val saved = db.channelChecks().getAll(many(20)).map { it.creatorId }.toSet()
    assertTrue("answers in before the pause are kept", saved.size >= RESULTS_PER_SAVE)

    // A new refresher on the same database is what the app sees after its process was killed.
    val shown = mutableListOf<FeedStatus>()
    var second: FeedRefresher? = null
    val watched = ChannelVideoSource { id ->
      second?.let { shown += it.status.value }
      source.latest(id)
    }
    second = feedRefresher(this, db, watched, now = { 2_000 })
    second.refreshIfStale()?.join()

    assertEquals("the count carries on instead of starting at 0", FeedStatus(true, saved.size, 20), shown.first())

    assertEquals(many(20).toSet() - saved, asked.toSet())
    assertEquals(20 - saved.size, asked.size)
  }

  @Test
  fun theLongestOverdueChannelsGoFirst() = runTest {
    val ids = many(6)
    db.creators().upsert(ids.map { creator(it) })
    val dueAt = listOf(500L, 100L, 400L, 200L, 600L, 300L)
    db.channelChecks().upsert(ids.zip(dueAt) { id, at -> ChannelCheckEntity(id, nextDueAt = at) })

    feedRefresher(this, db, source, now = { 1_000 }).refreshIfStale()?.join()

    assertEquals(ids.zip(dueAt).sortedBy { it.second }.map { it.first }, asked)
  }

  @Test
  fun aRefusalShowsWhyAndHoldsOffEvenAPull() = runTest {
    seed()
    val refused = ChannelVideoSource {
      asked += it
      ChannelFetch.Refused(429)
    }
    val refresher = feedRefresher(this, db, refused, now = { 5_000 })
    refresher.refreshNow()?.join()
    assertEquals(FeedStatus(stopped = StopReason.Refused), refresher.status.value)

    asked.clear()
    refresher.refreshNow()?.join()
    assertEquals(emptyList<String>(), asked)
  }
}
