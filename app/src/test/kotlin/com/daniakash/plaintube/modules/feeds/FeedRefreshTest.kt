package com.daniakash.plaintube.modules.feeds

import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Virtual time is how these tests see the pauses between batches.
@OptIn(ExperimentalCoroutinesApi::class)
class FeedRefreshTest {
  private val asked = mutableListOf<String>()

  private fun ids(count: Int) = (0 until count).map { "UCchannel${it.toString().padStart(13, '0')}" }

  private fun upload(channelId: String) = FeedVideo("v${channelId.takeLast(10)}", "Upload", channelId, publishedAt = 1)

  private fun source(answer: (Int, String) -> ChannelFetch) = ChannelVideoSource { id ->
    val n = synchronized(asked) { asked.add(id).let { asked.size - 1 } }
    answer(n, id)
  }

  private suspend fun refresh(ids: List<String>, source: ChannelVideoSource, stored: MutableList<FeedVideo>) =
    refreshChannels(ids, source, store = { stored += it }, random = Random(7))

  @Test
  fun aThousandCreatorsAreAskedFourAtATimeWithPausesBetween() = runTest {
    val inFlight = AtomicInteger()
    val most = AtomicInteger()
    val all = ids(1000)
    val stored = mutableListOf<FeedVideo>()
    val progress = mutableListOf<RefreshProgress>()
    val result =
      refreshChannels(
        all,
        ChannelVideoSource { id ->
          most.accumulateAndGet(inFlight.incrementAndGet(), ::maxOf)
          delay(50)
          inFlight.decrementAndGet()
          ChannelFetch.Videos(listOf(upload(id)))
        },
        store = { stored += it },
        random = Random(1),
        onProgress = { progress += it },
      )

    assertEquals(RefreshResult.Done(checked = 1000, videos = 1000, missing = 0), result)
    assertEquals(FEED_BATCH, most.get())
    assertEquals(all.toSet(), stored.map { it.channelId }.toSet())
    assertEquals(RefreshProgress(1000, 1000), progress.last())
    // 250 batches of 50 ms with at least 400 ms between each.
    assertTrue(currentTime >= 250 * 50 + 249 * 400)
  }

  @Test
  fun aRefusalStopsEverythingAfterItsBatch() = runTest {
    val stored = mutableListOf<FeedVideo>()
    val result =
      refresh(
        ids(40),
        source { n, id -> if (n == 5) ChannelFetch.Refused(429) else ChannelFetch.Videos(listOf(upload(id))) },
        stored,
      )

    assertEquals(RefreshResult.Stopped(StopReason.Refused, checked = 8), result)
    assertEquals(8, asked.size)
    assertEquals(7, stored.size)
  }

  @Test
  fun oneMissingChannelIsSkippedButARunOfThemStops() = runTest {
    val stored = mutableListOf<FeedVideo>()
    val one =
      refresh(
        ids(12),
        source { n, id -> if (n == 2) ChannelFetch.NotFound else ChannelFetch.Videos(listOf(upload(id))) },
        stored,
      )
    assertEquals(RefreshResult.Done(checked = 12, videos = 11, missing = 1), one)

    asked.clear()
    val run =
      refresh(
        ids(40),
        source { n, id -> if (n in 3..9) ChannelFetch.NotFound else ChannelFetch.Videos(listOf(upload(id))) },
        stored,
      )
    assertEquals(RefreshResult.Stopped(StopReason.ChannelsMissing, checked = 8), run)
  }

  @Test
  fun failuresBackOffAndARunOfThemStops() = runTest {
    val stored = mutableListOf<FeedVideo>()
    val starts = mutableListOf<Long>()
    val flaky = ChannelVideoSource { id ->
      starts += currentTime
      if (starts.size <= 4) ChannelFetch.Failed("timeout") else ChannelFetch.Videos(listOf(upload(id)))
    }
    val recovered = refresh(ids(12), flaky, stored)
    assertEquals(RefreshResult.Done(checked = 12, videos = 8, missing = 0), recovered)
    assertEquals("a failed batch waits two seconds before the next", 2_000L, starts[4] - starts[0])
    assertTrue("then the short pause comes back", starts[8] - starts[4] <= 1_200L)

    val down = refresh(ids(40), source { _, _ -> ChannelFetch.Failed("offline") }, stored)
    assertEquals(RefreshResult.Stopped(StopReason.Offline, checked = 8), down)
  }

  @Test
  fun backoffGrowsAndIsCapped() {
    assertEquals(2_000L, pauseBeforeNextBatch(RefreshTally(failedBatches = 1), Random(1)))
    assertEquals(4_000L, pauseBeforeNextBatch(RefreshTally(failedBatches = 2), Random(1)))
    assertEquals(30_000L, pauseBeforeNextBatch(RefreshTally(failedBatches = 9), Random(1)))
    val pause = pauseBeforeNextBatch(RefreshTally(), Random(1))
    assertTrue(pause in 400L..1_200L)
  }

  @Test
  fun feedsGoStaleAfterSixHours() {
    val hour = 60L * 60 * 1000
    assertTrue(isFeedStale(null, now = 0))
    assertFalse(isFeedStale(lastRefreshAt = 10 * hour, now = 15 * hour))
    assertTrue(isFeedStale(lastRefreshAt = 10 * hour, now = 16 * hour))
  }
}
