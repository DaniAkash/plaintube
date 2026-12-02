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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

/** Which followed channels a pull to refresh is about. */
sealed interface ChannelGroup {
  /** Every channel in at least one folder. */
  data object Sorted : ChannelGroup

  data class InFolder(val folderId: Long) : ChannelGroup

  /** The channels not in any folder yet. */
  data object Unsorted : ChannelGroup
}

/**
 * Starts and stops feed refreshes; starting returns the refresh in progress. A refresh only ever starts from something
 * the user did (opening the app with channels due, pulling to refresh, finishing an import) and stops when the app
 * leaves the screen; nothing runs in the background. [checkOne] asks for one channel's feed on its own, within the same
 * cool-down and daily allowance; null means they did not allow it and nothing was asked.
 */
data class FeedRefresher(
  val status: State<FeedStatus>,
  val refreshIfStale: () -> Job?,
  val refreshNow: (ChannelGroup) -> Job?,
  val pause: () -> Unit,
  val checkOne: suspend (String) -> ChannelFetch? = { ChannelFetch.Failed("No feed source") },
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

/** Passes requests on to [source], counting each as it is sent. [takeNew] gives how many were sent since last asked. */
private data class CountedSource(val source: ChannelVideoSource, val takeNew: () -> Int)

private fun counted(source: ChannelVideoSource): CountedSource {
  var sent = 0
  return CountedSource(
    ChannelVideoSource { id ->
      sent++
      source.latest(id)
    },
    takeNew = { sent.also { sent = 0 } },
  )
}

/**
 * Takes every request sent since last asked off today's allowance, along with whatever [change] does to the limits. It
 * finishes even when the refresh is cancelled, so a request that was sent is never left out.
 */
private suspend fun RefreshContext.charge(requests: CountedSource, change: (FeedLimits) -> FeedLimits = { it }) =
  withContext(NonCancellable) {
    val count = requests.takeNew()
    settings.updateFeedLimits { change(it.afterRequests(count, localDay(now(), zone))) }
  }

/**
 * Asks for [channelId]'s feed, counted against today's allowance before it is sent; null when a cool-down or the
 * allowance rules it out. A refusal starts the saved cool-down.
 */
private suspend fun RefreshContext.fetchOne(channelId: String): ChannelFetch? {
  var allowed = false
  settings.updateFeedLimits { limits ->
    val day = localDay(now(), zone)
    allowed = now() >= limits.coolDownUntil && limits.requestsLeft(day) > 0
    if (allowed) limits.afterRequests(1, day) else limits
  }
  val fetch = if (allowed) source.latest(channelId) else null
  if (fetch is ChannelFetch.Refused) {
    withContext(NonCancellable) { settings.updateFeedLimits { it.afterRefusal(fetch.retryAfterMs, now(), random) } }
  }
  return fetch
}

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
  return if (due == 0 || budget <= 0) {
    null
  } else {
    val requests = counted(source)
    try {
      checkDue(requests, status, budget, due)
    } finally {
      charge(requests)
    }
  }
}

/** Checks up to [budget] of the [due] channels, saving each answer as it goes, and keeps the limits up to date. */
private suspend fun RefreshContext.checkDue(
  requests: CountedSource,
  status: MutableState<FeedStatus>,
  budget: Int,
  due: Int,
): RefreshResult {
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
        charge(requests)
      },
    )
  val result =
    checkDueChannels(
      queue,
      requests.source,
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
  charge(requests) { if (refused != null) it.afterRefusal(refused.retryAfterMs, now(), random) else it.afterCleanRun() }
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
 * or cut short carries on where it stopped. Opening the app checks what is due; pulling to refresh also makes due the
 * channels of one [ChannelGroup] not checked in the last 15 minutes, or in the last day when quiet. After YouTube
 * refuses, nothing is asked until the saved cool-down ends, even after a restart or a pull.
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

  suspend fun dueFromPull(group: ChannelGroup) =
    library
      .channelChecks()
      .dueNow(now(), (group as? ChannelGroup.InFolder)?.folderId, filed = group != ChannelGroup.Unsorted)

  fun start(pulled: ChannelGroup?): Job? {
    val running = job?.takeIf { it.isActive }
    if (running != null) {
      if (pulled != null) scope.launch { dueFromPull(pulled) }
      return running
    }
    return scope
      .launch {
        if (pulled != null && now() >= settings.feedLimits().coolDownUntil) dueFromPull(pulled)
        context.run(status)
      }
      .also { job = it }
  }

  fun pause() {
    job?.cancel()
    job = null
    if (status.value.running) status.value = FeedStatus(updatedAt = status.value.updatedAt)
  }

  suspend fun checkOne(channelId: String): ChannelFetch? =
    context.fetchOne(channelId).also { fetch ->
      if (fetch is ChannelFetch.Refused) {
        pause()
        status.value =
          status.value.copy(stopped = StopReason.Refused, pausedUntil = settings.feedLimits().coolDownUntil)
      }
    }

  return FeedRefresher(
    status,
    refreshIfStale = { start(pulled = null) },
    refreshNow = { start(pulled = it) },
    ::pause,
    ::checkOne,
  )
}
