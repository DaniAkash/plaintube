package com.daniakash.plaintube.modules.feeds

import kotlin.math.min
import kotlin.random.Random
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext

/** Channels asked at the same time. */
const val PARALLEL_CHECKS = 3

/** Channels checked between longer rests. */
const val CHECKS_PER_ROUND = 50

/** At most this many channels are checked each time the app opens or the user pulls to refresh. */
const val RUN_BUDGET = 300

/** Results saved together in one transaction. */
const val RESULTS_PER_SAVE = 4

/** A refresh stops when this many of the last [CIRCUIT_WINDOW] answers were failures. */
const val CIRCUIT_FAILURES = 5
const val CIRCUIT_WINDOW = 10

private const val GAP_MIN_MS = 300L
private const val GAP_MAX_MS = 900L
private const val REST_MIN_MS = 6_000L
private const val REST_MAX_MS = 12_000L

/** Why a refresh stopped before every due channel was checked. */
enum class StopReason {
  /** YouTube answered 403 or 429. */
  Refused,

  /** Too many requests failed while the phone was online. */
  Failing,
}

/** What one channel's feed gave. */
data class ChannelResult(val channelId: String, val fetch: ChannelFetch)

/** How a refresh ended. [retryAfterMs] is what YouTube asked for when it refused. */
sealed interface RefreshResult {
  data class Done(val checked: Int) : RefreshResult

  data class Stopped(val reason: StopReason, val checked: Int, val retryAfterMs: Long? = null) : RefreshResult
}

/**
 * The running count of a refresh, updated with every answer. [recent] holds whether each of the last answers failed.
 */
data class RefreshTally(
  val checked: Int = 0,
  val recent: List<Boolean> = emptyList(),
  val stop: StopReason? = null,
  val retryAfterMs: Long? = null,
)

/** The tally once [fetch] is in. A refusal stops at once; too many recent failures trip the circuit. */
fun RefreshTally.after(fetch: ChannelFetch): RefreshTally {
  if (fetch is ChannelFetch.Refused) return copy(stop = StopReason.Refused, retryAfterMs = fetch.retryAfterMs)
  val failed = fetch is ChannelFetch.Failed || fetch == ChannelFetch.NotFound
  val recent = (recent + failed).takeLast(CIRCUIT_WINDOW)
  val tripped = recent.count { it } >= CIRCUIT_FAILURES
  return copy(checked = checked + 1, recent = recent, stop = stop ?: StopReason.Failing.takeIf { tripped })
}

/** Where a refresh gets its channels and puts its answers. [next] never returns a channel in its skip set. */
data class CheckQueue(
  val next: suspend (limit: Int, skip: Set<String>) -> List<String>,
  val record: suspend (List<ChannelResult>) -> Unit,
)

/**
 * Checks the channels [queue] says are due, in rounds of [CHECKS_PER_ROUND] with a rest between rounds, at most
 * [budget] in all. Answers are recorded a few at a time, and whatever was answered is recorded even when the refresh is
 * cancelled, so the next refresh carries on with what is still due. A failure while [network] is offline is not held
 * against the channel: the refresh waits for a connection, reporting it through [onWaiting], and asks again. Stops at
 * once when YouTube refuses, and when too many recent requests failed.
 */
suspend fun checkDueChannels(
  queue: CheckQueue,
  source: ChannelVideoSource,
  budget: Int = RUN_BUDGET,
  random: Random = Random.Default,
  network: NetworkWatch = AlwaysOnline,
  onWaiting: (Boolean) -> Unit = {},
  onChecked: (ChannelResult) -> Unit = {},
): RefreshResult {
  val tried = mutableSetOf<String>()
  val answered = mutableSetOf<String>()
  val pending = mutableListOf<ChannelResult>()
  var tally = RefreshTally()
  suspend fun save() {
    if (pending.isEmpty()) return
    val batch = pending.toList()
    pending.clear()
    // A save that has started always finishes, even when the refresh is paused meanwhile.
    withContext(NonCancellable) { queue.record(batch) }
  }
  try {
    while (tally.stop == null && answered.size < budget) {
      val round = queue.next(min(CHECKS_PER_ROUND, budget - answered.size), tried)
      if (round.isEmpty()) break
      if (tried.isNotEmpty()) delay(random.nextLong(REST_MIN_MS, REST_MAX_MS + 1))
      tried += round
      var offline = false
      checkRound(round, source, random) { result ->
        if (result.fetch is ChannelFetch.Failed && !network.online()) {
          offline = true
          return@checkRound false
        }
        answered += result.channelId
        tally = tally.after(result.fetch)
        if (result.fetch !is ChannelFetch.Refused) {
          pending += result
          onChecked(result)
        }
        if (pending.size >= RESULTS_PER_SAVE) save()
        tally.stop == null
      }
      save()
      if (offline) {
        tried.removeAll(round.toSet() - answered)
        onWaiting(true)
        network.awaitOnline()
        onWaiting(false)
      }
    }
  } finally {
    save()
  }
  val stop = tally.stop ?: return RefreshResult.Done(tally.checked)
  return RefreshResult.Stopped(stop, tally.checked, tally.retryAfterMs)
}

/**
 * Asks [source] for each of [ids], [PARALLEL_CHECKS] at a time with a short random gap between requests, handing each
 * answer to [onResult] as it arrives. When [onResult] returns false, requests still in flight are cancelled.
 */
private suspend fun checkRound(
  ids: List<String>,
  source: ChannelVideoSource,
  random: Random,
  onResult: suspend (ChannelResult) -> Boolean,
) = coroutineScope {
  val slots = Semaphore(PARALLEL_CHECKS)
  val answers = Channel<ChannelResult>(Channel.UNLIMITED)
  launch {
    ids.forEachIndexed { index, id ->
      if (index > 0) delay(random.nextLong(GAP_MIN_MS, GAP_MAX_MS + 1))
      slots.acquire()
      launch {
        try {
          answers.send(ChannelResult(id, source.latest(id)))
        } finally {
          slots.release()
        }
      }
    }
  }
  var going = true
  var received = 0
  while (going && received < ids.size) {
    going = onResult(answers.receive())
    received++
  }
  coroutineContext.cancelChildren()
}
