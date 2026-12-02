package com.daniakash.plaintube.modules.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayAnswerTest {
  private val queue = PlayQueue(listOf("a", "b", "c"), index = 1)
  private val one = PlayQueue(listOf("a"))

  private fun tap(id: String, folderId: Long? = null) = PlayRequest(listOf(id), folderId = folderId)

  private fun all(vararg ids: String) = PlayRequest(ids.toList(), kind = PlayKind.All)

  @Test
  fun withNothingQueuedATapPlaysAndReplacesTheOneOpenVideo() {
    assertEquals(PlayAnswer.Start(PlayQueue(listOf("x"))), answerTo(tap("x"), null, open = false))
    assertEquals(PlayAnswer.Start(PlayQueue(listOf("x"), folderId = 4)), answerTo(tap("x", 4), one, open = true))
    assertEquals(PlayAnswer.Show, answerTo(tap("a"), one, open = true))
    assertEquals(PlayAnswer.Start(one), answerTo(tap("a"), one, open = false))
    assertNull(answerTo(PlayRequest(emptyList()), queue, open = true))
  }

  @Test
  fun aPlaylistStartsWholeAtTheTappedVideoOnlyWhenNothingIsQueued() {
    val request = PlayRequest(listOf("x", "y", "z"), startIndex = 1)
    assertEquals(PlayAnswer.Start(PlayQueue(listOf("x", "y", "z"), index = 1)), answerTo(request, one, open = true))
    val added = PlayQueue(listOf("a", "b", "c", "y"), index = 1)
    assertEquals(PlayAnswer.Added(added, listOf("y")), answerTo(request, queue, open = true))
  }

  @Test
  fun withAQueueATapAddsToTheEndAndNeverTakesAnythingAway() {
    val answer = answerTo(tap("x"), queue, open = true) as PlayAnswer.Added
    assertEquals(listOf("a", "b", "c", "x"), answer.queue.ids)
    assertEquals("b", answer.queue.current)
    assertEquals(PlayAnswer.AlreadyQueued, answerTo(tap("c"), queue, open = true))
    assertEquals("an earlier one too", PlayAnswer.AlreadyQueued, answerTo(tap("a"), queue, open = true))
    assertEquals(PlayAnswer.Show, answerTo(tap("b"), queue, open = true))
  }

  @Test
  fun aTapPlaysAtOnceWhileThePlayerIsClosedOrTheQueueEnded() {
    val closed = answerTo(tap("x", folderId = 9), queue, open = false) as PlayAnswer.StartKept
    assertEquals(listOf("a", "b", "x", "c"), closed.queue.ids)
    assertEquals("x", closed.queue.current)
    assertEquals(9L, closed.queue.folderId)

    val ended = queue.jumpTo(2)!!.afterEnded()
    val next = answerTo(tap("a"), ended, open = true) as PlayAnswer.StartKept
    assertEquals(listOf("b", "c", "a"), next.queue.ids)
    assertEquals("a", next.queue.current)
    assertTrue("c played", "c" in next.queue.played)
    assertEquals(PlayAnswer.Show, answerTo(tap("c"), ended, open = true))
    assertEquals(PlayAnswer.StartKept(ended.started()), answerTo(tap("c"), ended, open = false))
  }

  @Test
  fun playAllBecomesQueueAllOnceThereIsAQueue() {
    assertEquals(PlayAnswer.Start(PlayQueue(listOf("x", "y"))), answerTo(all("x", "y"), one, open = true))
    val answer = answerTo(all("c", "x", "a", "y"), queue, open = true) as PlayAnswer.Added
    assertEquals(listOf("a", "b", "c", "x", "y"), answer.queue.ids)
    assertEquals(listOf("x", "y"), answer.videoIds)
    assertEquals("b", answer.queue.current)
    assertEquals(PlayAnswer.AlreadyQueued, answerTo(all("c", "a"), queue, open = true))
    assertTrue("also while the player is closed", answerTo(all("x"), queue, open = false) is PlayAnswer.Added)
  }
}
