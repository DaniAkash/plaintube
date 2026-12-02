package com.daniakash.plaintube.modules.feeds

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.ChannelCheckEntity
import com.daniakash.plaintube.modules.db.CheckStatus
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.createFolder
import java.io.File
import java.time.ZoneOffset
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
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
    store =
      PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
        File(folder.root, "settings.preferences_pb")
      }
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
    val refresher = feedRefresher(this, db, store, source, now = { 1_000 })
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
    assertEquals(FeedStatus(updatedAt = 1_000), refresher.status.value)
  }

  @Test
  fun checkedChannelsWaitUntilTheyAreDueAgain() = runTest {
    seed()
    var now = 1_000L
    val refresher = feedRefresher(this, db, store, source, now = { now })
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
    val refresher = feedRefresher(this, db, store, source, now = { now })
    refresher.refreshIfStale()?.join()
    asked.clear()

    now += 10 * 60 * 1000
    refresher.refreshNow(ChannelGroup.Unsorted)?.join()
    assertEquals(emptyList<String>(), asked)

    now += 6 * 60 * 1000
    refresher.refreshNow(ChannelGroup.Unsorted)?.join()
    assertEquals(setOf("UCalpha", "UCbeta"), asked.toSet())
  }

  @Test
  fun aPullChecksTheSelectedTabsChannelsExceptHiddenRecentAndQuietOnes() = runTest {
    val now = 100 * 24 * hour
    val kitchen = db.createFolder("Kitchen", now = 1)
    val space = db.createFolder("Space", now = 1)
    fun checked(id: String, hoursAgo: Double, newestDaysAgo: Int?) =
      ChannelCheckEntity(
        id,
        lastCheckedAt = now - (hoursAgo * hour).toLong(),
        newestVideoAt = newestDaysAgo?.let { now - it * 24 * hour },
        nextDueAt = now + hour,
      )
    val checks =
      listOf(
        checked("UCbread", 0.5, 13),
        checked("UCrecent", 0.2, 1),
        checked("UCquiet", 23.0, 14),
        checked("UCsilent", 23.0, null),
        checked("UCquietyesterday", 25.0, 14),
        checked("UChidden", 30.0, 1),
        checked("UCmoon", 0.5, 1),
        checked("UCloose", 0.5, 1),
        checked("UCscheduled", 72.0, 20).copy(nextDueAt = now - hour),
      )
    db.creators().upsert(checks.map { creator(it.creatorId).copy(hidden = it.creatorId == "UChidden") })
    val inKitchen = listOf("UCbread", "UCrecent", "UCquiet", "UCsilent", "UCquietyesterday", "UChidden")
    db.folders().addCreators(inKitchen.map { FolderCreatorEntity(kitchen, it) } + FolderCreatorEntity(space, "UCmoon"))

    suspend fun askedBy(group: ChannelGroup): Set<String> {
      db.channelChecks().upsert(checks)
      asked.clear()
      feedRefresher(this, db, store, source, now = { now }).refreshNow(group)?.join()
      return asked.toSet()
    }
    assertEquals(setOf("UCscheduled", "UCbread", "UCquietyesterday"), askedBy(ChannelGroup.InFolder(kitchen)))
    assertEquals(setOf("UCscheduled", "UCmoon"), askedBy(ChannelGroup.InFolder(space)))
    assertEquals(setOf("UCscheduled", "UCbread", "UCquietyesterday", "UCmoon"), askedBy(ChannelGroup.Sorted))
    assertEquals(setOf("UCscheduled", "UCloose"), askedBy(ChannelGroup.Unsorted))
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
    val first = feedRefresher(this, db, store, stalls, now = { 1_000 })
    val job = first.refreshIfStale()!!
    sixthAsked.await()
    first.pause()
    job.join()
    val saved = db.channelChecks().getAll(many(20)).map { it.creatorId }.toSet()
    assertTrue("answers in before the pause are kept", saved.size >= 4)

    // A new refresher on the same database is what the app sees after its process was killed.
    val shown = mutableListOf<FeedStatus>()
    var second: FeedRefresher? = null
    val watched = ChannelVideoSource { id ->
      second?.let { shown += it.status.value }
      source.latest(id)
    }
    second = feedRefresher(this, db, store, watched, now = { 2_000 })
    second.refreshIfStale()?.join()

    val opening = shown.first()
    assertEquals(
      "the count carries on instead of starting at 0",
      Triple(true, saved.size, 20),
      Triple(opening.running, opening.checked, opening.total),
    )

    assertEquals(many(20).toSet() - saved, asked.toSet())
    assertEquals(20 - saved.size, asked.size)
  }

  @Test
  fun theLongestOverdueChannelsGoFirst() = runTest {
    val ids = many(6)
    db.creators().upsert(ids.map { creator(it) })
    val dueAt = listOf(500L, 100L, 400L, 200L, 600L, 300L)
    db.channelChecks().upsert(ids.zip(dueAt) { id, at -> ChannelCheckEntity(id, nextDueAt = at) })

    feedRefresher(this, db, store, source, now = { 1_000 }).refreshIfStale()?.join()

    assertEquals(ids.zip(dueAt).sortedBy { it.second }.map { it.first }, asked)
  }

  @Test
  fun aRefusalPausesCheckingEvenAfterARestartAndAPull() = runTest {
    seed()
    val refused = ChannelVideoSource {
      asked += it
      ChannelFetch.Refused(429, retryAfterMs = 3 * hour)
    }
    val refresher = feedRefresher(this, db, store, refused, now = { 5_000 }, random = Random(4))
    refresher.refreshNow(ChannelGroup.Unsorted)?.join()
    val pausedUntil = store.feedLimits().coolDownUntil
    assertTrue(
      "Retry-After is longer than the first hour, so it wins",
      pausedUntil - 5_000 in 3 * hour..(3.3 * hour).toLong(),
    )
    assertEquals(StopReason.Refused, refresher.status.value.stopped)
    assertEquals(pausedUntil, refresher.status.value.pausedUntil)

    // A fresh refresher on the same store is the app after a restart.
    asked.clear()
    val restarted = feedRefresher(this, db, store, source, now = { 5_000 + 2 * hour })
    restarted.refreshNow(ChannelGroup.Unsorted)?.join()
    assertEquals(emptyList<String>(), asked)
    assertEquals(StopReason.Refused, restarted.status.value.stopped)

    feedRefresher(this, db, store, source, now = { 5_000 + 4 * hour }).refreshNow(ChannelGroup.Unsorted)?.join()
    assertEquals(setOf("UCalpha", "UCbeta"), asked.toSet())
    assertEquals("a clean refresh starts the next cool-down from an hour", 0, store.feedLimits().coolDownStep)
  }

  @Test
  fun oneChannelAskedForOnItsOwnKeepsToTheSameLimits() = runTest {
    val now = 10L * 24 * hour
    val day = localDay(now, ZoneOffset.UTC)
    val sentAt = mutableListOf<Int>()
    val counting = ChannelVideoSource { id ->
      sentAt += store.feedLimits().requestsToday
      source.latest(id)
    }
    val refresher = feedRefresher(this, db, store, counting, now = { now }, zone = ZoneOffset.UTC)

    assertTrue(refresher.checkOne("UCalpha") is ChannelFetch.Videos)
    assertEquals("already counted when it is sent", listOf(1), sentAt)

    store.updateFeedLimits { FeedLimits(requestDay = day, requestsToday = DAILY_REQUESTS) }
    assertEquals(null, refresher.checkOne("UCalpha"))
    store.updateFeedLimits { FeedLimits(coolDownUntil = now + 1) }
    assertEquals(null, refresher.checkOne("UCalpha"))
    assertEquals(listOf("UCalpha"), asked)
  }

  @Test
  fun aRefusalForOneChannelStartsTheSavedPauseAndStopsARunningRefresh() = runTest {
    seed()
    val refreshing = CompletableDeferred<Unit>()
    val refusesNew = ChannelVideoSource { id ->
      if (id == "UCnew") {
        ChannelFetch.Refused(403)
      } else {
        refreshing.complete(Unit)
        awaitCancellation()
      }
    }
    val refresher = feedRefresher(this, db, store, refusesNew, now = { 5_000 }, random = Random(4))
    val running = refresher.refreshIfStale()!!
    refreshing.await()

    assertEquals(ChannelFetch.Refused(403), refresher.checkOne("UCnew"))
    running.join()

    val limits = store.feedLimits()
    assertTrue("paused for about an hour", limits.coolDownUntil - 5_000 in hour..(1.1 * hour).toLong())
    assertEquals(1, limits.coolDownStep)
    val status = refresher.status.value
    assertEquals(
      Triple(false, StopReason.Refused, limits.coolDownUntil),
      Triple(status.running, status.stopped, status.pausedUntil),
    )
  }

  @Test
  fun aDayAllowsOnlySoManyRequests() = runTest {
    db.creators().upsert(many(30).map { creator(it) })
    val now = 10L * 24 * hour
    store.updateFeedLimits {
      FeedLimits(requestDay = localDay(now, ZoneOffset.UTC), requestsToday = DAILY_REQUESTS - 12)
    }

    feedRefresher(this, db, store, source, now = { now }, zone = ZoneOffset.UTC).refreshIfStale()?.join()
    assertEquals(12, asked.size)
    assertEquals(DAILY_REQUESTS, store.feedLimits().requestsToday)

    asked.clear()
    feedRefresher(this, db, store, source, now = { now + 24 * hour }, zone = ZoneOffset.UTC).refreshIfStale()?.join()
    assertEquals("a new day starts a new allowance", 18, asked.size)
  }

  @Test
  fun aRefusalCountsEveryRequestAlreadySent() = runTest {
    db.creators().upsert(many(10).map { creator(it) })
    val allSent = CompletableDeferred<Unit>()
    val source = ChannelVideoSource { id ->
      asked += id
      if (asked.size == PARALLEL_CHECKS) allSent.complete(Unit)
      if (id != asked.first()) awaitCancellation()
      allSent.await()
      ChannelFetch.Refused(429)
    }

    feedRefresher(this, db, store, source, now = { 1_000 }).refreshIfStale()?.join()

    assertEquals(PARALLEL_CHECKS, asked.size)
    assertEquals(asked.size, store.feedLimits().requestsToday)
    assertEquals("the cool-down is saved with it", 1, store.feedLimits().coolDownStep)
  }

  @Test
  fun leavingTheAppCountsEveryRequestAlreadySent() = runTest {
    db.creators().upsert(many(10).map { creator(it) })
    val allSent = CompletableDeferred<Unit>()
    val source = ChannelVideoSource { id ->
      asked += id
      if (asked.size >= 2) {
        if (asked.size == 1 + PARALLEL_CHECKS) allSent.complete(Unit)
        awaitCancellation()
      }
      ChannelFetch.Videos(emptyList())
    }
    val refresher = feedRefresher(this, db, store, source, now = { 1_000 })
    val job = refresher.refreshIfStale()!!
    allSent.await()
    refresher.pause()
    job.join()

    assertEquals(1 + PARALLEL_CHECKS, asked.size)
    assertEquals(asked.size, store.feedLimits().requestsToday)
  }

  @Test
  fun youTubeAnswersFromTheNetworkBecomeChecksAndACoolDown() = runTest {
    val server = MockWebServer()
    server.start()
    try {
      db.creators().upsert(listOf(creator("UCalpha")))
      server.enqueue(MockResponse.Builder().code(503).build())
      val http = youTubeFeedSource(lazyOf(OkHttpClient()), server.url("/"), now = { 1_000 })
      feedRefresher(this, db, store, http, now = { 1_000 }, random = Random(5)).refreshIfStale()?.join()
      val failed = db.channelChecks().get("UCalpha")!!
      assertEquals(CheckStatus.Failed, failed.lastStatus)
      assertEquals(1, failed.failures)
      assertTrue("a server error is tried again within 15 minutes", failed.nextDueAt - 1_000 in 0..15 * 60 * 1000L)

      server.enqueue(MockResponse.Builder().code(429).addHeader("Retry-After", "7200").build())
      feedRefresher(this, db, store, http, now = { 1_000 + hour }, random = Random(5)).refreshIfStale()?.join()
      val until = store.feedLimits().coolDownUntil - (1_000 + hour)
      assertTrue(until in 2 * hour..(2.2 * hour).toLong())
      assertEquals("a refused channel stays due", CheckStatus.Failed, db.channelChecks().get("UCalpha")!!.lastStatus)

      server.enqueue(MockResponse.Builder().code(403).build())
      feedRefresher(this, db, store, http, now = { 1_000 + 4 * hour }, random = Random(5)).refreshIfStale()?.join()
      val second = store.feedLimits().coolDownUntil - (1_000 + 4 * hour)
      assertTrue("a second refusal in a row waits two hours", second in 2 * hour..(2.2 * hour).toLong())
    } finally {
      server.close()
    }
  }
}
