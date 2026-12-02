package com.daniakash.plaintube.modules.feeds

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedLimitsTest {
  private val hour = 60L * 60 * 1000
  private val now = 1_000_000L * hour

  @Test
  fun coolDownStartsAtAnHourDoublesAndStopsAtADay() {
    var limits = FeedLimits()
    val waits =
      (1..8).map {
        limits = limits.afterRefusal(retryAfterMs = null, now, Random(it))
        limits.coolDownUntil - now
      }
    listOf(1L, 2, 4, 8, 16, 24, 24, 24).zip(waits).forEach { (hours, wait) ->
      assertTrue("$wait for $hours h", wait in hours * hour..(hours * hour * 1.1).toLong())
    }
    assertEquals(0, limits.afterCleanRun().coolDownStep)
  }

  @Test
  fun aLongerRetryAfterWinsButNeverPastADay() {
    val asked = FeedLimits().afterRefusal(retryAfterMs = 5 * hour, now, Random(1)).coolDownUntil - now
    assertTrue(asked in 5 * hour..(5.5 * hour).toLong())
    val shorter = FeedLimits().afterRefusal(retryAfterMs = 60_000, now, Random(1)).coolDownUntil - now
    assertTrue(shorter >= hour)
    val huge = FeedLimits().afterRefusal(retryAfterMs = 100 * hour, now, Random(1)).coolDownUntil - now
    assertTrue(huge <= (24 * hour * 1.1).toLong())
  }

  @Test
  fun theDailyAllowanceStartsAgainAtLocalMidnight() {
    val zone = ZoneId.of("Asia/Kolkata")
    fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    val evening = localDay(at("2026-12-02T23:59:00"), zone)
    val morning = localDay(at("2026-12-03T00:01:00"), zone)
    assertEquals(evening + 1, morning)

    val used = FeedLimits().afterRequests(2_000, evening).afterRequests(400, evening)
    assertEquals(DAILY_REQUESTS - 2_400, used.requestsLeft(evening))
    assertEquals(DAILY_REQUESTS, used.requestsLeft(morning))
    assertEquals(7, used.afterRequests(7, morning).requestsToday)
  }

  @Test
  fun retryAfterIsSecondsOrAnHttpDate() {
    assertEquals(120_000L, retryAfterMs("120", now = 0))
    val at = 1_796_169_600_000L
    assertEquals(90_000L, retryAfterMs("Wed, 02 Dec 2026 00:01:30 GMT", now = at))
    assertEquals(0L, retryAfterMs("Tue, 01 Dec 2026 00:00:00 GMT", now = at))
    assertNull(retryAfterMs("soon", now = 0))
    assertNull(retryAfterMs(null, now = 0))
  }
}
