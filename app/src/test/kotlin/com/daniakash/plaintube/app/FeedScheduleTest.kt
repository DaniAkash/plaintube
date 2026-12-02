package com.daniakash.plaintube.app

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.feeds.FeedRefresher
import com.daniakash.plaintube.modules.feeds.FeedStatus
import com.daniakash.plaintube.testing.testGraph
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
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
  private val graph by lazy { testGraph(folder.root).copy(feeds = feeds) }

  @After fun close() = graph.library.close()

  /** The app's lifecycle, as the process owner reports it. */
  private val owner =
    object : LifecycleOwner {
      override val lifecycle = LifecycleRegistry.createUnsafe(this)
    }

  private var onboarded = true
  private val now = 100L * 24 * 60 * 60 * 1000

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
      runCurrent()
      assertEquals(listOf("start"), events)

      move(Lifecycle.State.CREATED)
      move(Lifecycle.State.STARTED)
      runCurrent()
      assertEquals(listOf("start", "pause", "start"), events)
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
  fun oldVideosAreDeletedOnceTheRefreshIsDone() =
    runTest(StandardTestDispatcher()) {
      seedOldVideo()
      graph.screenDrawn.value = true
      schedule()
      move(Lifecycle.State.STARTED)
      runCurrent()
      assertEquals(listOf("start"), events)
      assertEquals(listOf("old00000001"), feed())

      running.single().complete()
      awaitEmptyFeed()
      assertEquals(listOf("start", "clean up"), events)
    }

  @Test
  fun leavingDuringARefreshCleansNothingUpAndTheNextVisitCleansUpOnce() =
    runTest(StandardTestDispatcher()) {
      seedOldVideo()
      graph.screenDrawn.value = true
      schedule()
      move(Lifecycle.State.STARTED)
      runCurrent()
      move(Lifecycle.State.CREATED)
      runCurrent()
      assertEquals(listOf("start", "pause"), events)
      assertEquals(listOf("old00000001"), feed())

      move(Lifecycle.State.STARTED)
      runCurrent()
      running.last().complete()
      awaitEmptyFeed()
      assertEquals(listOf("start", "pause", "start", "clean up"), events)
    }
}
