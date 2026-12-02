package com.daniakash.plaintube.modules.feeds

import com.daniakash.plaintube.modules.db.ChannelCheckEntity
import com.daniakash.plaintube.modules.db.CheckStatus
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelChecksTest {
  private val hour = 60L * 60 * 1000
  private val day = 24 * hour
  private val now = 1_000 * day

  @Test
  fun busierCreatorsAreCheckedMoreOften() {
    assertEquals(6 * hour, checkInterval(now - hour, now))
    assertEquals(6 * hour, checkInterval(now - 47 * hour, now))
    assertEquals(day, checkInterval(now - 2 * day, now))
    assertEquals(day, checkInterval(now - 13 * day, now))
    assertEquals(3 * day, checkInterval(now - 14 * day, now))
    assertEquals(3 * day, checkInterval(now - 89 * day, now))
    assertEquals(7 * day, checkInterval(now - 90 * day, now))
    assertEquals(7 * day, checkInterval(null, now))
  }

  @Test
  fun jitterStaysWithinATenthEitherWay() {
    val random = Random(11)
    val spread = (1..2_000).map { jittered(day, random) }
    assertTrue(spread.all { it in (day - day / 10)..(day + day / 10) })
    assertTrue("it actually spreads", spread.max() - spread.min() > day / 10)
  }

  @Test
  fun aNewUploadMovesAQuietCreatorUpAtOnce() {
    val quiet = ChannelCheckEntity("UCquiet", newestVideoAt = now - 200 * day, nextDueAt = now)
    val fresh = FeedVideo("quiet000001", "Back again", "UCquiet", publishedAt = now - hour)
    val next = nextCheck(quiet, "UCquiet", ChannelFetch.Videos(listOf(fresh)), now, Random(1))
    assertEquals(now - hour, next.newestVideoAt)
    assertEquals(CheckStatus.Ok, next.lastStatus)
    assertTrue(next.nextDueAt - now in (5.4 * hour).toLong()..(6.6 * hour).toLong())

    val stillQuiet = nextCheck(quiet, "UCquiet", ChannelFetch.Videos(emptyList()), now, Random(1))
    assertTrue(stillQuiet.nextDueAt - now in (6.3 * day).toLong()..(7.7 * day).toLong())
  }
}
