package com.daniakash.plaintube.modules.feeds

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * What the app shows about refreshing feeds: while [running], [checked] of [total] followed creators are up to date.
 * [waitingForNetwork] while a running refresh waits for a connection. [stopped] says why the last refresh ended early,
 * and [pausedUntil] is when checking may start again after YouTube asked PlainTube to slow down. [updatedAt] is the
 * last time a feed was read.
 */
data class FeedStatus(
  val running: Boolean = false,
  val checked: Int = 0,
  val total: Int = 0,
  val stopped: StopReason? = null,
  val waitingForNetwork: Boolean = false,
  val pausedUntil: Long? = null,
  val updatedAt: Long? = null,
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
  val source: ChannelVideoSource = ChannelVideoSource { ChannelFetch.Failed("No feed source") },
)

/** A refresher that never fetches. */
val NoFeedRefresh =
  FeedRefresher(mutableStateOf(FeedStatus()), refreshIfStale = { null }, refreshNow = { null }, pause = {})

/** Everything one refresh needs. */
private data class RefreshContext(
  val library: PlainTubeDatabase,
  val settings: DataStore<Preferences>,
  val source: ChannelVideoSource,
  val network: NetworkWatch,
  val now: () -> Long,
  val random: Random,
  val zone: ZoneId,
  val trace: (String) -> Unit,
)

/**
 * Checks the channels that are due, oldest first, within the cool-down and today's allowance of requests; null when
 * nothing ran.
 */
private suspend fun RefreshContext.run(status: MutableState<FeedStatus>): RefreshResult? {
  val limits = settings.feedLimits()
  if (now() < limits.coolDownUntil) {
    status.value = status.value.copy(stopped = StopReason.Refused, pausedUntil = limits.coolDownUntil)
    return null
  }
  val budget = minOf(RUN_BUDGET, limits.requestsLeft(localDay(now(), zone)))
  val due = library.channelChecks().dueCount(now())
  return if (due == 0 || budget <= 0) null else checkDue(status, budget, due)
}

/** Checks up to [budget] of the [due] channels, saving each answer as it goes, and keeps the limits up to date. */
private suspend fun RefreshContext.checkDue(status: MutableState<FeedStatus>, budget: Int, due: Int): RefreshResult {
  val checks = library.channelChecks()
  val total = checks.followedCount()
  status.value = FeedStatus(running = true, checked = total - due, total = total, updatedAt = status.value.updatedAt)
  var saved = SaveCounts(0, 0, 0)
  var saves = 0
  val queue =
    CheckQueue(
      next = { limit, skip -> checks.due(now(), limit + skip.size).filterNot { it in skip }.take(limit) },
      record = { results ->
        val counts = library.recordChecks(results, now(), random)
        if (results.any { it.fetch is ChannelFetch.Videos }) status.value = status.value.copy(updatedAt = now())
        saved =
          SaveCounts(saved.checks + counts.checks, saved.videos + counts.videos, saved.unchanged + counts.unchanged)
        saves++
        settings.updateFeedLimits { it.afterRequests(results.size, localDay(now(), zone)) }
      },
    )
  val result =
    checkDueChannels(
      queue,
      source,
      budget = budget,
      random = random,
      network = network,
      onWaiting = { waiting -> status.value = status.value.copy(waitingForNetwork = waiting) },
    ) {
      status.value = status.value.copy(checked = (status.value.checked + 1).coerceAtMost(total))
    }
  val summary =
    listOf(
      "${saved.checks} checks saved in $saves saves",
      "${saved.unchanged} unchanged",
      "${saved.videos} video rows written",
    )
  trace("refresh $result: ${summary.joinToString(", ")}")
  val refused = (result as? RefreshResult.Stopped)?.takeIf { it.reason == StopReason.Refused }
  if (refused != null) {
    settings.updateFeedLimits {
      it.afterRequests(1, localDay(now(), zone)).afterRefusal(refused.retryAfterMs, now(), random)
    }
  } else {
    settings.updateFeedLimits { it.afterCleanRun() }
  }
  status.value =
    FeedStatus(
      stopped = (result as? RefreshResult.Stopped)?.reason,
      pausedUntil = refused?.let { settings.feedLimits().coolDownUntil },
      updatedAt = status.value.updatedAt,
    )
  return result
}

/**
 * Refreshes followed creators' uploads from [source] in [scope], one due channel at a time, so a refresh that is paused
 * or cut short carries on where it stopped. Opening the app checks what is due; pulling to refresh also makes due every
 * channel not checked in the last 15 minutes. After YouTube refuses, nothing is asked until the saved cool-down ends,
 * even after a restart or a pull.
 */
fun feedRefresher(
  scope: CoroutineScope,
  library: PlainTubeDatabase,
  settings: DataStore<Preferences>,
  source: ChannelVideoSource,
  network: NetworkWatch = AlwaysOnline,
  now: () -> Long = System::currentTimeMillis,
  random: Random = Random.Default,
  zone: ZoneId = ZoneId.systemDefault(),
  trace: (String) -> Unit = {},
): FeedRefresher {
  val context = RefreshContext(library, settings, source, network, now, random, zone, trace)
  val status = mutableStateOf(FeedStatus())
  var job: Job? = null
  scope.launch {
    val last = library.channelChecks().lastSuccessAt()
    if (status.value.updatedAt == null) status.value = status.value.copy(updatedAt = last)
  }

  suspend fun dueFromPull() = library.channelChecks().dueNow(now(), checkedBefore = now() - PULL_RECHECK_MS)

  fun start(pulled: Boolean): Job? {
    val running = job?.takeIf { it.isActive }
    if (running != null) {
      if (pulled) scope.launch { dueFromPull() }
      return running
    }
    return scope
      .launch {
        if (pulled && now() >= settings.feedLimits().coolDownUntil) dueFromPull()
        context.run(status)
      }
      .also { job = it }
  }

  fun pause() {
    job?.cancel()
    job = null
    if (status.value.running) status.value = FeedStatus(updatedAt = status.value.updatedAt)
  }

  return FeedRefresher(
    status,
    refreshIfStale = { start(pulled = false) },
    refreshNow = { start(pulled = true) },
    ::pause,
    source,
  )
}
