package com.daniakash.plaintube.modules.feeds

import kotlin.math.min
import kotlin.random.Random
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

/** Channels asked at the same time. */
const val FEED_BATCH = 4

/** Feeds are checked again on app open once the last full refresh is this old. */
const val STALE_AFTER_MS = 6L * 60 * 60 * 1000

private const val MISSING_RUN = 5
private const val FAILED_RUN = 8
private const val PAUSE_MIN_MS = 400L
private const val PAUSE_MAX_MS = 1_200L
private const val BACKOFF_BASE_MS = 2_000L
private const val BACKOFF_MAX_MS = 30_000L
private const val BACKOFF_MAX_DOUBLINGS = 4

/** True when the feeds have never been refreshed, or not for [STALE_AFTER_MS]. */
fun isFeedStale(lastRefreshAt: Long?, now: Long): Boolean =
  lastRefreshAt == null || now - lastRefreshAt >= STALE_AFTER_MS

/** Why a refresh stopped before the last channel. */
enum class StopReason {
  /** YouTube answered 403 or 429. */
  Refused,

  /** Several channels in a row no longer exist, which points at a broken source rather than deleted channels. */
  ChannelsMissing,

  /** The network or YouTube kept failing. */
  Offline,
}

/** How far a refresh has got. */
data class RefreshProgress(val checked: Int, val total: Int)

/** How a refresh ended. */
sealed interface RefreshResult {
  data class Done(val checked: Int, val videos: Int, val missing: Int) : RefreshResult

  data class Stopped(val reason: StopReason, val checked: Int) : RefreshResult
}

/** The running count of a refresh, updated once per batch. */
data class RefreshTally(
  val checked: Int = 0,
  val videos: Int = 0,
  val missing: Int = 0,
  val missingRun: Int = 0,
  val failedRun: Int = 0,
  val failedBatches: Int = 0,
  val stop: StopReason? = null,
)

/** The tally once a batch's [results] are in, in channel order. */
fun RefreshTally.after(results: List<ChannelFetch>): RefreshTally {
  var next = copy(checked = checked + results.size)
  for (result in results) {
    next =
      when (result) {
        is ChannelFetch.Videos -> next.copy(videos = next.videos + result.videos.size, missingRun = 0, failedRun = 0)
        ChannelFetch.NotFound -> next.copy(missing = next.missing + 1, missingRun = next.missingRun + 1)
        is ChannelFetch.Failed -> next.copy(failedRun = next.failedRun + 1)
        is ChannelFetch.Refused -> next.copy(stop = StopReason.Refused)
      }
  }
  val failedBatches = if (results.any { it is ChannelFetch.Failed }) failedBatches + 1 else 0
  val stop =
    next.stop
      ?: when {
        next.missingRun >= MISSING_RUN -> StopReason.ChannelsMissing
        next.failedRun >= FAILED_RUN -> StopReason.Offline
        else -> null
      }
  return next.copy(failedBatches = failedBatches, stop = stop)
}

/** The wait before the next batch: a short random pause, or a growing backoff after failures. */
fun pauseBeforeNextBatch(tally: RefreshTally, random: Random): Long =
  if (tally.failedBatches > 0)
    min(BACKOFF_MAX_MS, BACKOFF_BASE_MS shl (tally.failedBatches - 1).coerceAtMost(BACKOFF_MAX_DOUBLINGS))
  else random.nextLong(PAUSE_MIN_MS, PAUSE_MAX_MS + 1)

/**
 * Asks [source] for every channel in [channelIds], [FEED_BATCH] at a time with a pause between batches, and hands each
 * batch's uploads to [store]. Stops at once when YouTube refuses, and after a run of missing channels or failures.
 */
suspend fun refreshChannels(
  channelIds: List<String>,
  source: ChannelVideoSource,
  store: suspend (List<FeedVideo>) -> Unit,
  random: Random = Random.Default,
  onProgress: (RefreshProgress) -> Unit = {},
): RefreshResult {
  var tally = RefreshTally()
  onProgress(RefreshProgress(0, channelIds.size))
  for ((index, batch) in channelIds.chunked(FEED_BATCH).withIndex()) {
    if (index > 0) delay(pauseBeforeNextBatch(tally, random))
    val results = coroutineScope { batch.map { id -> async { source.latest(id) } }.awaitAll() }
    val videos = results.filterIsInstance<ChannelFetch.Videos>().flatMap { it.videos }
    if (videos.isNotEmpty()) store(videos)
    tally = tally.after(results)
    onProgress(RefreshProgress(tally.checked, channelIds.size))
    tally.stop?.let {
      return RefreshResult.Stopped(it, tally.checked)
    }
  }
  return RefreshResult.Done(tally.checked, tally.videos, tally.missing)
}
