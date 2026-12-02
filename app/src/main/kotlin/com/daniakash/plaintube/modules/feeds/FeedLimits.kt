package com.daniakash.plaintube.modules.feeds

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import java.time.Instant
import java.time.ZoneId
import kotlin.math.min
import kotlin.random.Random
import kotlinx.coroutines.flow.first

/** At most this many feed requests a day, counted from local midnight. */
const val DAILY_REQUESTS = 2_500

private const val HOUR_MS = 60L * 60 * 1000
private const val COOL_DOWN_BASE_MS = HOUR_MS
private const val COOL_DOWN_MAX_MS = 24 * HOUR_MS
private const val COOL_DOWN_MAX_STEP = 5
private const val JITTER_PARTS = 10

/**
 * What limits feed refreshes across app restarts: no request before [coolDownUntil] after YouTube refused, how many
 * refusals in a row led there, and how many requests were made on local day [requestDay].
 */
data class FeedLimits(
  val coolDownUntil: Long = 0,
  val coolDownStep: Int = 0,
  val requestDay: Long = 0,
  val requestsToday: Int = 0,
)

private object LimitKeys {
  val coolDownUntil = longPreferencesKey("feed_cool_down_until")
  val coolDownStep = intPreferencesKey("feed_cool_down_step")
  val requestDay = longPreferencesKey("feed_request_day")
  val requestsToday = intPreferencesKey("feed_requests_today")
}

/** The local calendar day [now] falls on, as days since 1970-01-01. */
fun localDay(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
  Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()

/** Requests still allowed on [day]; a new day starts from the full allowance. */
fun FeedLimits.requestsLeft(day: Long): Int = if (day != requestDay) DAILY_REQUESTS else DAILY_REQUESTS - requestsToday

/** The limits once [count] more requests were made on [day]. */
fun FeedLimits.afterRequests(count: Int, day: Long): FeedLimits =
  if (day != requestDay) copy(requestDay = day, requestsToday = count) else copy(requestsToday = requestsToday + count)

/**
 * The limits after YouTube refused at [now]: no requests for an hour, doubling with each refusal in a row up to a day,
 * or for as long as YouTube's Retry-After asked when that is longer, plus up to a tenth more at random.
 */
fun FeedLimits.afterRefusal(retryAfterMs: Long?, now: Long, random: Random): FeedLimits {
  val backoff = min(COOL_DOWN_MAX_MS, COOL_DOWN_BASE_MS shl coolDownStep.coerceAtMost(COOL_DOWN_MAX_STEP))
  val wait = min(COOL_DOWN_MAX_MS, maxOf(backoff, retryAfterMs ?: 0))
  val jitter = random.nextLong(0, wait / JITTER_PARTS + 1)
  return copy(coolDownUntil = now + wait + jitter, coolDownStep = coolDownStep + 1)
}

/** The limits after a refresh that YouTube did not refuse: the next refusal starts from an hour again. */
fun FeedLimits.afterCleanRun(): FeedLimits = copy(coolDownStep = 0)

private fun Preferences.toFeedLimits() =
  FeedLimits(
    coolDownUntil = this[LimitKeys.coolDownUntil] ?: 0,
    coolDownStep = this[LimitKeys.coolDownStep] ?: 0,
    requestDay = this[LimitKeys.requestDay] ?: 0,
    requestsToday = this[LimitKeys.requestsToday] ?: 0,
  )

suspend fun DataStore<Preferences>.feedLimits(): FeedLimits = data.first().toFeedLimits()

/** Writes the limits [transform] returns in one edit. */
suspend fun DataStore<Preferences>.updateFeedLimits(transform: (FeedLimits) -> FeedLimits) {
  edit { prefs ->
    val next = transform(prefs.toFeedLimits())
    prefs[LimitKeys.coolDownUntil] = next.coolDownUntil
    prefs[LimitKeys.coolDownStep] = next.coolDownStep
    prefs[LimitKeys.requestDay] = next.requestDay
    prefs[LimitKeys.requestsToday] = next.requestsToday
  }
}
