package com.daniakash.plaintube.app

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.data.DeviceStores
import com.daniakash.plaintube.modules.db.ChannelCheckEntity
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.feeds.FeedRefresher
import com.daniakash.plaintube.modules.feeds.FeedStatus
import com.daniakash.plaintube.modules.legal.CONSENT_VERSION
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.modules.updates.NoUpdateChecks
import com.daniakash.plaintube.testing.testGraph
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class FeedScheduleTest {
  @get:Rule val folder = TemporaryFolder()

  private val events = mutableListOf<String>()
  private val running = mutableListOf<CompletableJob>()
  private val feeds =
    FeedRefresher(
      mutableStateOf(FeedStatus()),
      refreshIfStale = {
        events += "start"
        Job().also { running += it }
      },
      refreshNow = { null },
      pause = {
        events += "pause"
        running.forEach { it.cancel() }
      },
    )
  private var stores = DeviceStores()
  private val updateEvents = mutableListOf<String>()
  private val updates = NoUpdateChecks.copy(checkIfDue = { updateEvents += "check" }, stop = { updateEvents += "stop" })
  private val graph by lazy { testGraph(folder.root).copy(feeds = feeds, stores = stores, updates = updates) }

  @After fun close() = graph.library.close()

  /** The app's lifecycle, as the process owner reports it. */
  private val owner =
    object : LifecycleOwner {
      override val lifecycle = LifecycleRegistry.createUnsafe(this)
    }

  private var onboarded = true
  private var now = 100L * 24 * HOUR_MS

  /**
   * Runs the test's coroutines, waiting for the database and settings threads, until [expected] is all that happened.
   */
  private fun TestScope.awaitEvents(vararg expected: String, from: List<String> = events) {
    repeat(WAITS) {
      runCurrent()
      if (from == expected.toList()) return
      Thread.sleep(WAIT_MS)
    }
    assertEquals(expected.toList(), from)
  }

  private suspend fun agree() {
    graph.settings.updateSettings { it.copy(onboarded = true, consentVersion = CONSENT_VERSION) }
  }

  private suspend fun seedOldVideo() {
    graph.library
      .creators()
      .upsert(listOf(CreatorEntity("UCa", "A", "https://www.youtube.com/channel/UCa", "Sky", 1, "takeout")))
    graph.library
      .videos()
      .upsert(listOf(VideoEntity("old00000001", "Old", publishedAt = 5, creatorId = "UCa", fetchedAt = 1)))
  }

  private suspend fun feed() = graph.library.videos().observeFeed(limit = 10).first().map { it.id }

  private suspend fun awaitEmptyFeed() {
    graph.library.videos().observeFeed(limit = 10).first { it.isEmpty() }
  }

  private fun TestScope.schedule() =
    scheduleFeeds(
      owner.lifecycle,
      backgroundScope,
      graph,
      now = {
        events += "clean up"
        now
      },
      onboarded = { onboarded },
    )

  private fun move(state: Lifecycle.State) {
    owner.lifecycle.currentState = state
  }

  @Test
  fun refreshStartsOnceTheFirstScreenIsDrawnAndPausesWhenTheAppLeaves() =
    runTest(StandardTestDispatcher()) {
      schedule()
      move(Lifecycle.State.STARTED)
      runCurrent()
      assertEquals(emptyList<String>(), events)

      graph.screenDrawn.value = true
      awaitEvents("clean up", "start")

      move(Lifecycle.State.CREATED)
      move(Lifecycle.State.STARTED)
      awaitEvents("clean up", "start", "pause", "clean up", "start")
    }

  @Test
  fun leavingBeforeTheFirstFrameStartsNothing() =
    runTest(StandardTestDispatcher()) {
      schedule()
      move(Lifecycle.State.STARTED)
      move(Lifecycle.State.CREATED)
      graph.screenDrawn.value = true
      runCurrent()
      assertEquals(listOf("pause"), events)
    }

  @Test
  fun nothingIsFetchedBeforeOnboarding() =
    runTest(StandardTestDispatcher()) {
      onboarded = false
      graph.screenDrawn.value = true
      schedule()
      move(Lifecycle.State.STARTED)
      runCurrent()
      assertEquals(emptyList<String>(), events)
    }

  @Test
  fun oldVideosTheRefreshDidNotRenewAreDeletedOnceItIsDone() =
    runTest(StandardTestDispatcher()) {
      seedOldVideo()
      graph.screenDrawn.value = true
      schedule()
      move(Lifecycle.State.STARTED)
      awaitEvents("clean up", "start")
      assertEquals(listOf("old00000001"), feed())

      running.single().complete()
      awaitEvents("clean up", "start", "clean up")
      awaitEmptyFeed()
    }

  @Test
  fun aVisitTooShortToFinishItsRefreshStillDeletesWhatTheRefreshWouldNotRenew() =
    runTest(StandardTestDispatcher()) {
      seedOldVideo()
      graph.library
        .channelChecks()
        .upsert(listOf(ChannelCheckEntity("UCa", lastCheckedAt = now - HOUR_MS, nextDueAt = now + HOUR_MS)))
      graph.screenDrawn.value = true
      schedule()
      move(Lifecycle.State.STARTED)
      awaitEvents("clean up", "start")
      assertEquals(emptyList<String>(), feed())
    }

  @Test
  fun afterADayOfShortVisitsTheNextOneDeletesOldVideosBeforeItsRefresh() =
    runTest(StandardTestDispatcher()) {
      seedOldVideo()
      graph.screenDrawn.value = true
      schedule()
      move(Lifecycle.State.STARTED)
      awaitEvents("clean up", "start")
      move(Lifecycle.State.CREATED)
      now += 23 * HOUR_MS
      move(Lifecycle.State.STARTED)
      awaitEvents("clean up", "start", "pause", "clean up", "start")
      assertEquals(listOf("old00000001"), feed())

      move(Lifecycle.State.CREATED)
      now += 2 * HOUR_MS
      move(Lifecycle.State.STARTED)
      awaitEvents("clean up", "start", "pause", "clean up", "start", "pause", "clean up", "start")
      assertEquals(emptyList<String>(), feed())
    }

  @Test
  fun leavingDuringTheFirstCleanUpStopsItAndTheNextVisitWaitsForItToEnd() =
    runTest(StandardTestDispatcher()) {
      val clearing = CompletableDeferred<Unit>()
      stores =
        DeviceStores(
          clearHttpCache = {
            events += "clearing"
            withContext(NonCancellable) {
              clearing.await()
              events += "cleared"
            }
          },
        )
      graph.screenDrawn.value = true
      schedule()
      move(Lifecycle.State.STARTED)
      awaitEvents("clean up", "clearing")

      move(Lifecycle.State.CREATED)
      move(Lifecycle.State.STARTED)
      awaitEvents("clean up", "clearing", "pause")

      clearing.complete(Unit)
      awaitEvents("clean up", "clearing", "pause", "cleared", "clean up", "clearing", "cleared", "start")
    }

  @Test
  fun updatesAreCheckedOnEachVisitWithoutWaitingForTheFeeds() =
    runTest(StandardTestDispatcher()) {
      agree()
      schedule()
      move(Lifecycle.State.STARTED)
      runCurrent()
      assertEquals(emptyList<String>(), updateEvents)

      graph.screenDrawn.value = true
      awaitEvents("check", from = updateEvents)
      assertEquals(true, running.none { it.isCompleted })

      move(Lifecycle.State.CREATED)
      awaitEvents("check", "stop", from = updateEvents)
      move(Lifecycle.State.STARTED)
      awaitEvents("check", "stop", "check", from = updateEvents)
    }

  @Test
  fun updatesAreNotCheckedBeforeTheUserAgreedToTheCurrentPolicy() =
    runTest(StandardTestDispatcher()) {
      graph.settings.updateSettings { it.copy(onboarded = true, consentVersion = CONSENT_VERSION - 1) }
      graph.screenDrawn.value = true
      schedule()
      move(Lifecycle.State.STARTED)
      awaitEvents("clean up", "start")
      assertEquals(emptyList<String>(), updateEvents)

      agree()
      awaitEvents("check", from = updateEvents)
    }
}

private const val HOUR_MS = 60L * 60 * 1000
private const val WAITS = 500
private const val WAIT_MS = 10L
