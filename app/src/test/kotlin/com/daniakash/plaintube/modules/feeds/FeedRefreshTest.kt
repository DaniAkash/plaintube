package com.daniakash.plaintube.modules.feeds

import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Virtual time is how these tests see the gaps between requests and the rests between rounds.
@OptIn(ExperimentalCoroutinesApi::class)
class FeedRefreshTest {
  private val asked = mutableListOf<String>()
  private val recorded = mutableListOf<ChannelResult>()

  private fun ids(count: Int) = (0 until count).map { "UCchannel${it.toString().padStart(13, '0')}" }

  private fun upload(channelId: String) = FeedVideo("v${channelId.takeLast(10)}", "Upload", channelId, publishedAt = 1)

  /** A queue over [due] that, like the database, stops offering a channel once its answer is recorded. */
  private fun queue(due: List<String>) =
    CheckQueue(
      next = { limit, skip ->
        val done = recorded.map { it.channelId }.toSet()
        due.filter { it !in skip && it !in done }.take(limit)
      },
      record = { recorded += it },
    )

  private fun source(answer: (Int, String) -> ChannelFetch) = ChannelVideoSource { id ->
    val n = synchronized(asked) { asked.add(id).let { asked.size - 1 } }
    answer(n, id)
  }

  private val answersAll = source { _, id -> ChannelFetch.Videos(listOf(upload(id))) }

  @Test
  fun dueChannelsAreAskedThreeAtATimeWithRestsBetweenRounds() = runTest {
    val inFlight = AtomicInteger()
    val most = AtomicInteger()
    val due = ids(120)
    val result =
      checkDueChannels(
        queue(due),
        ChannelVideoSource { id ->
          most.accumulateAndGet(inFlight.incrementAndGet(), ::maxOf)
          delay(2_000)
          inFlight.decrementAndGet()
          asked += id
          ChannelFetch.Videos(listOf(upload(id)))
        },
        random = Random(1),
      )

    assertEquals(RefreshResult.Done(checked = 120), result)
    assertEquals(PARALLEL_CHECKS, most.get())
    assertEquals(due, recorded.map { it.channelId })
    // Three rounds of 50, 50 and 20 with a rest of at least six seconds between them.
    assertTrue(currentTime >= 2 * 6_000 + 119 * 300)
  }

  @Test
  fun oneRefreshChecksNoMoreThanItsBudget() = runTest {
    val result = checkDueChannels(queue(ids(400)), answersAll, random = Random(2))
    assertEquals(RefreshResult.Done(checked = RUN_BUDGET), result)
    assertEquals(RUN_BUDGET, asked.size)
  }

  @Test
  fun aRefusalStopsEverythingAndLeavesThatChannelDue() = runTest {
    val result =
      checkDueChannels(
        queue(ids(40)),
        source { n, id -> if (n == 5) ChannelFetch.Refused(429) else ChannelFetch.Videos(listOf(upload(id))) },
        random = Random(3),
      )

    assertTrue(result is RefreshResult.Stopped && result.reason == StopReason.Refused)
    assertTrue(asked.size < 10)
    assertTrue(asked[5] !in recorded.map { it.channelId })
    assertEquals(asked.take(5), recorded.map { it.channelId }.take(5))
  }

  @Test
  fun oneFailureIsSkippedButFiveOfTheLastTenStop() = runTest {
    val one =
      checkDueChannels(
        queue(ids(12)),
        source { n, id -> if (n == 2) ChannelFetch.Failed("HTTP 503") else ChannelFetch.Videos(listOf(upload(id))) },
      )
    assertEquals(RefreshResult.Done(checked = 12), one)

    recorded.clear()
    asked.clear()
    val failing =
      checkDueChannels(
        queue(ids(40)),
        source { n, id ->
          if (n % 2 == 1) ChannelFetch.Failed("HTTP 503") else ChannelFetch.Videos(listOf(upload(id)))
        },
      )
    assertEquals(StopReason.Failing, (failing as RefreshResult.Stopped).reason)
    assertTrue(asked.size < 15)
  }

  @Test
  fun goneChannelsDoNotStopTheRest() = runTest {
    val result =
      checkDueChannels(
        queue(ids(30)),
        source { n, id -> if (n < 12) ChannelFetch.NotFound else ChannelFetch.Videos(listOf(upload(id))) },
      )
    assertEquals(RefreshResult.Done(checked = 30), result)
    assertEquals(12, recorded.count { it.fetch == ChannelFetch.NotFound })
  }

  @Test
  fun aRefusalCarriesRetryAfter() = runTest {
    val result = checkDueChannels(queue(ids(5)), source { _, _ -> ChannelFetch.Refused(429, retryAfterMs = 60_000) })
    assertEquals(60_000L, (result as RefreshResult.Stopped).retryAfterMs)
  }

  @Test
  fun failuresWhileOfflineAreNotCountedAndTheChannelIsAskedAgainOnceOnline() = runTest {
    var online = false
    val back = CompletableDeferred<Unit>()
    val waits = mutableListOf<Boolean>()
    val network = NetworkWatch(online = { online }, awaitOnline = { back.await() })
    val result = async {
      checkDueChannels(
        queue(ids(10)),
        source { _, id -> if (online) ChannelFetch.Videos(listOf(upload(id))) else ChannelFetch.Failed("no route") },
        network = network,
        onWaiting = { waits += it },
      )
    }
    delay(60_000)
    assertEquals(listOf(true), waits)
    assertEquals(emptyList<ChannelResult>(), recorded)

    online = true
    back.complete(Unit)
    assertEquals(RefreshResult.Done(checked = 10), result.await())
    assertEquals(listOf(true, false), waits)
    assertEquals(ids(10).toSet(), recorded.map { it.channelId }.toSet())
    assertTrue(recorded.all { it.fetch is ChannelFetch.Videos })
  }

  @Test
  fun answersAlreadyInAreSavedWhenTheRefreshIsCancelled() = runTest {
    val stuck = CompletableDeferred<Unit>()
    val job = launch {
      checkDueChannels(
        queue(ids(40)),
        source { n, id ->
          if (n >= 7) {
            stuck.complete(Unit)
            ChannelFetch.Failed("never")
          } else {
            ChannelFetch.Videos(listOf(upload(id)))
          }
        }
          .let { inner ->
            ChannelVideoSource { id ->
              val answer = inner.latest(id)
              if (answer is ChannelFetch.Failed) awaitCancellation() else answer
            }
          },
      )
    }
    stuck.await()
    delay(5_000)
    job.cancel()
    job.join()

    assertEquals(ids(7), recorded.map { it.channelId })
  }
}
