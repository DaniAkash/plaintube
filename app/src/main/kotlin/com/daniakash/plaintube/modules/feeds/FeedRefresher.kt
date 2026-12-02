package com.daniakash.plaintube.modules.feeds

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val REFUSED_COOLDOWN_MS = 60L * 60 * 1000

/**
 * What the app shows about refreshing feeds: while [running], [checked] of [total] followed creators are up to date.
 * [stopped] says why the last refresh ended early.
 */
data class FeedStatus(
  val running: Boolean = false,
  val checked: Int = 0,
  val total: Int = 0,
  val stopped: StopReason? = null,
)

/**
 * Starts and stops feed refreshes; starting returns the refresh in progress. A refresh only ever starts from something
 * the user did (opening the app with channels due, pulling to refresh, finishing an import) and stops when the app
 * leaves the screen; nothing runs in the background.
 */
data class FeedRefresher(
  val status: State<FeedStatus>,
  val refreshIfStale: () -> Job?,
  val refreshNow: () -> Job?,
  val pause: () -> Unit,
)

/** A refresher that never fetches. */
val NoFeedRefresh =
  FeedRefresher(mutableStateOf(FeedStatus()), refreshIfStale = { null }, refreshNow = { null }, pause = {})

/** Everything one refresh needs. */
private data class RefreshContext(
  val library: PlainTubeDatabase,
  val source: ChannelVideoSource,
  val now: () -> Long,
  val random: Random,
)

/** Checks the channels that are due, oldest first, saving each answer as it goes; null when nothing was due. */
private suspend fun RefreshContext.run(status: MutableState<FeedStatus>): RefreshResult? {
  val checks = library.channelChecks()
  val due = checks.dueCount(now())
  if (due == 0) return null
  val total = checks.followedCount()
  status.value = FeedStatus(running = true, checked = total - due, total = total)
  val queue =
    CheckQueue(
      next = { limit, skip -> checks.due(now(), limit + skip.size).filterNot { it in skip }.take(limit) },
      record = { results -> library.recordChecks(results, now(), random) },
    )
  val result =
    checkDueChannels(queue, source, random = random) {
      status.value = status.value.copy(checked = (status.value.checked + 1).coerceAtMost(total))
    }
  status.value = FeedStatus(stopped = (result as? RefreshResult.Stopped)?.reason)
  return result
}

/**
 * Refreshes followed creators' uploads from [source] in [scope], one due channel at a time, so a refresh that is paused
 * or cut short carries on where it stopped. Opening the app checks what is due; pulling to refresh also makes due every
 * channel not checked in the last 15 minutes. After YouTube refuses, further refreshes wait an hour, even when asked
 * for.
 */
fun feedRefresher(
  scope: CoroutineScope,
  library: PlainTubeDatabase,
  source: ChannelVideoSource,
  now: () -> Long = System::currentTimeMillis,
  random: Random = Random.Default,
): FeedRefresher {
  val context = RefreshContext(library, source, now, random)
  val status = mutableStateOf(FeedStatus())
  var job: Job? = null
  var refusedUntil = 0L

  suspend fun dueFromPull() = library.channelChecks().dueNow(now(), checkedBefore = now() - PULL_RECHECK_MS)

  fun start(pulled: Boolean): Job? {
    val running = job?.takeIf { it.isActive }
    return when {
      running != null -> running.also { if (pulled) scope.launch { dueFromPull() } }
      now() < refusedUntil -> null
      else ->
        scope
          .launch {
            if (pulled) dueFromPull()
            val result = context.run(status)
            if ((result as? RefreshResult.Stopped)?.reason == StopReason.Refused) {
              refusedUntil = now() + REFUSED_COOLDOWN_MS
            }
          }
          .also { job = it }
    }
  }

  fun pause() {
    job?.cancel()
    job = null
    if (status.value.running) status.value = FeedStatus()
  }

  return FeedRefresher(
    status,
    refreshIfStale = { start(pulled = false) },
    refreshNow = { start(pulled = true) },
    ::pause,
  )
}
