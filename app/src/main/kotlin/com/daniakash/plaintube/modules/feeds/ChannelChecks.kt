package com.daniakash.plaintube.modules.feeds

import com.daniakash.plaintube.modules.db.ChannelCheckEntity
import com.daniakash.plaintube.modules.db.CheckStatus

/** How long a checked channel waits before it is due again. */
const val CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000

/** The check row for [channelId] once [fetch] came back at [now], from its [previous] row if it had one. */
fun nextCheck(previous: ChannelCheckEntity?, channelId: String, fetch: ChannelFetch, now: Long): ChannelCheckEntity {
  val base = (previous ?: ChannelCheckEntity(channelId)).copy(lastCheckedAt = now)
  return when (fetch) {
    is ChannelFetch.Videos ->
      base.copy(
        lastSuccessAt = now,
        newestVideoAt = listOfNotNull(base.newestVideoAt, fetch.videos.maxOfOrNull { it.publishedAt }).maxOrNull(),
        failures = 0,
        notFoundRun = 0,
        lastStatus = CheckStatus.Ok,
        nextDueAt = now + CHECK_INTERVAL_MS,
      )
    ChannelFetch.NotFound ->
      base.copy(
        notFoundRun = base.notFoundRun + 1,
        lastStatus = CheckStatus.NotFound,
        nextDueAt = now + CHECK_INTERVAL_MS,
      )
    is ChannelFetch.Failed ->
      base.copy(failures = base.failures + 1, lastStatus = CheckStatus.Failed, nextDueAt = now + CHECK_INTERVAL_MS)
    is ChannelFetch.Refused -> base.copy(lastStatus = CheckStatus.Refused)
  }
}
