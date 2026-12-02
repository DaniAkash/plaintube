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

  @Test
  fun failuresWaitAJitteredTimeThatGrowsUpToADay() {
    val random = Random(9)
    assertTrue((1..200).all { retryDelay(1, random) in 0..15 * 60 * 1000L })
    assertTrue((1..200).all { retryDelay(3, random) in 0..60 * 60 * 1000L })
    assertTrue((1..200).all { retryDelay(30, random) in 0..day })
    assertTrue("full jitter reaches well past half the cap", (1..200).maxOf { retryDelay(30, random) } > day / 2)
  }

  @Test
  fun aChannelIsCalledGoneOnlyAfterThreeDaysOfNotFound() {
    var check: ChannelCheckEntity? = null
    var at = now
    repeat(2) {
      check = nextCheck(check, "UCgone", ChannelFetch.NotFound, at, Random(it))
      at += hour
    }
    assertEquals("two 404s on one day count once", 1, check!!.notFoundRun)
    at += day
    check = nextCheck(check, "UCgone", ChannelFetch.NotFound, at, Random(3))
    assertEquals(false, check.looksGone)
    assertTrue("checked again the next day", check.nextDueAt - at in (0.9 * day).toLong()..(1.1 * day).toLong())
    at += day
    check = nextCheck(check, "UCgone", ChannelFetch.NotFound, at, Random(4))
    assertTrue(check.looksGone)
    assertTrue("then weekly", check.nextDueAt - at >= (6.3 * day).toLong())

    val back = nextCheck(check, "UCgone", ChannelFetch.Videos(emptyList()), at + day, Random(5))
    assertEquals(false, back.looksGone)
    assertEquals(0, back.notFoundRun)
  }
}
