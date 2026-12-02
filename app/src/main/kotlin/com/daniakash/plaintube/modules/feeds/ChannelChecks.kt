package com.daniakash.plaintube.modules.feeds

import com.daniakash.plaintube.modules.db.ACTIVE_CHECK_MS
import com.daniakash.plaintube.modules.db.ACTIVE_UPLOAD_MS
import com.daniakash.plaintube.modules.db.ChannelCheckEntity
import com.daniakash.plaintube.modules.db.CheckStatus
import com.daniakash.plaintube.modules.db.OCCASIONAL_CHECK_MS
import com.daniakash.plaintube.modules.db.OCCASIONAL_UPLOAD_MS
import com.daniakash.plaintube.modules.db.QUIET_CHECK_MS
import com.daniakash.plaintube.modules.db.REGULAR_CHECK_MS
import com.daniakash.plaintube.modules.db.REGULAR_UPLOAD_MS
import kotlin.random.Random

/** A pull to refresh checks again only channels not checked within this long, the time YouTube caches a feed. */
const val PULL_RECHECK_MS = 15L * 60 * 1000

/** After this many 404s on different days a channel counts as gone and is only checked weekly. */
const val NOT_FOUND_RUNS = 3

private const val JITTER_PARTS = 10
private const val MINUTE_MS = 60L * 1000
private const val DAY_MS = 24 * 60 * MINUTE_MS
private const val RETRY_BASE_MS = 15 * MINUTE_MS
private const val RETRY_MAX_MS = DAY_MS
private const val RETRY_MAX_DOUBLINGS = 7

/**
 * When a channel whose feed failed [failures] times in a row may be asked again: a random wait between none and 15
 * minutes doubled for each earlier failure, at most a day.
 */
fun retryDelay(failures: Int, random: Random): Long {
  val cap = minOf(RETRY_MAX_MS, RETRY_BASE_MS shl (failures - 1).coerceIn(0, RETRY_MAX_DOUBLINGS))
  return random.nextLong(0, cap + 1)
}

/** True when YouTube has said for [NOT_FOUND_RUNS] days that this channel does not exist. */
val ChannelCheckEntity.looksGone: Boolean
  get() = lastStatus == CheckStatus.NotFound && notFoundRun >= NOT_FOUND_RUNS

/**
 * How long to wait before checking a creator again, from its newest upload: every 6 hours when that is under 2 days
 * old, daily under 14 days, every 3 days under 90 days, and weekly when older or unknown.
 */
fun checkInterval(newestVideoAt: Long?, now: Long): Long {
  val age = newestVideoAt?.let { now - it } ?: Long.MAX_VALUE
  return when {
    age < ACTIVE_UPLOAD_MS -> ACTIVE_CHECK_MS
    age < REGULAR_UPLOAD_MS -> REGULAR_CHECK_MS
    age < OCCASIONAL_UPLOAD_MS -> OCCASIONAL_CHECK_MS
    else -> QUIET_CHECK_MS
  }
}

/** [interval] moved by up to a tenth either way, so channels checked together drift apart. */
fun jittered(interval: Long, random: Random): Long {
  val spread = interval / JITTER_PARTS
  return interval + random.nextLong(-spread, spread + 1)
}

/**
 * The check row for [channelId] once [fetch] came back at [now], from its [previous] row if it had one; [unchanged]
 * when the feed listed exactly what it did last time. A new upload moves the channel to the interval its age calls for
 * straight away.
 */
fun nextCheck(
  previous: ChannelCheckEntity?,
  channelId: String,
  fetch: ChannelFetch,
  now: Long,
  random: Random = Random.Default,
  unchanged: Boolean = false,
): ChannelCheckEntity {
  val base = (previous ?: ChannelCheckEntity(channelId)).copy(lastCheckedAt = now)
  return when (fetch) {
    is ChannelFetch.Videos -> {
      val newest = listOfNotNull(base.newestVideoAt, fetch.videos.maxOfOrNull { it.publishedAt }).maxOrNull()
      base.copy(
        lastSuccessAt = now,
        newestVideoAt = newest,
        failures = 0,
        notFoundRun = 0,
        lastStatus = if (unchanged) CheckStatus.Unchanged else CheckStatus.Ok,
        nextDueAt = now + jittered(checkInterval(newest, now), random),
      )
    }
    ChannelFetch.NotFound -> {
      // Only one 404 a day counts towards calling the channel gone.
      val sameDay = previous?.lastStatus == CheckStatus.NotFound && now - (previous.lastCheckedAt ?: 0) < DAY_MS
      val runs = if (sameDay) base.notFoundRun else base.notFoundRun + 1
      val wait = if (runs >= NOT_FOUND_RUNS) jittered(QUIET_CHECK_MS, random) else jittered(DAY_MS, random)
      base.copy(notFoundRun = runs, lastStatus = CheckStatus.NotFound, nextDueAt = now + wait)
    }
    is ChannelFetch.Failed -> {
      val failures = base.failures + 1
      base.copy(failures = failures, lastStatus = CheckStatus.Failed, nextDueAt = now + retryDelay(failures, random))
    }
    is ChannelFetch.Refused -> base.copy(lastStatus = CheckStatus.Refused)
  }
}
