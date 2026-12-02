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

private const val JITTER_PARTS = 10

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
 * The check row for [channelId] once [fetch] came back at [now], from its [previous] row if it had one. A new upload
 * moves the channel to the interval its age calls for straight away.
 */
fun nextCheck(
  previous: ChannelCheckEntity?,
  channelId: String,
  fetch: ChannelFetch,
  now: Long,
  random: Random = Random.Default,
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
        lastStatus = CheckStatus.Ok,
        nextDueAt = now + jittered(checkInterval(newest, now), random),
      )
    }
    ChannelFetch.NotFound ->
      base.copy(
        notFoundRun = base.notFoundRun + 1,
        lastStatus = CheckStatus.NotFound,
        nextDueAt = now + jittered(checkInterval(base.newestVideoAt, now), random),
      )
    is ChannelFetch.Failed ->
      base.copy(
        failures = base.failures + 1,
        lastStatus = CheckStatus.Failed,
        nextDueAt = now + jittered(checkInterval(base.newestVideoAt, now), random),
      )
    is ChannelFetch.Refused -> base.copy(lastStatus = CheckStatus.Refused)
  }
}
