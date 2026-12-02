package com.daniakash.plaintube.app

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.feeds.FeedRefresher
import com.daniakash.plaintube.modules.feeds.FeedStatus
import com.daniakash.plaintube.testing.testGraph
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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
  private val running = mutableListOf<Job>()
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

  private fun TestScope.schedule() =
    scheduleFeeds(owner.lifecycle, backgroundScope, graph, now = { 1 }, onboarded = { onboarded })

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
}
