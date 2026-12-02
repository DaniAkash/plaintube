package com.daniakash.plaintube.modules.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayQueueTest {
  private val queue = PlayQueue(listOf("a", "b", "c", "d"), index = 1, played = setOf("a"))

  @Test
  fun stepsAndJumpsWithinTheQueueAndNowhereElse() {
    assertEquals("c", queue.step(1)!!.current)
    assertEquals("a", queue.step(-1)!!.current)
    assertNull(queue.jumpTo(7))
    assertNull(queue.jumpTo(-1))
    assertNull("already there", queue.jumpTo(1))
    val last = queue.jumpTo(3)!!
    assertEquals("d", last.current)
    assertFalse(last.hasNext)
    assertEquals("nothing is dropped by jumping over it", queue.ids, last.ids)
  }

  @Test
  fun aVideoEndingIsPlayedAndTheQueueMovesOnUntilItsEnd() {
    val next = queue.afterEnded()
    assertEquals("c", next.current)
    assertEquals(setOf("a", "b"), next.played)
    assertFalse(next.ended)

    val end = queue.jumpTo(3)!!.afterEnded()
    assertEquals("d", end.current)
    assertTrue(end.ended)
    assertEquals("everything stays", queue.ids, end.ids)
    assertEquals("c was jumped over", setOf("a", "d"), end.played)
    assertTrue("one video on its own just ends", PlayQueue(listOf("solo")).afterEnded().ended)
  }

  @Test
  fun startingAVideoAgainTakesItsPlayedMarkAway() {
    assertEquals(emptySet<String>(), queue.step(-1)!!.played)
    val ended = queue.jumpTo(3)!!.afterEnded()
    val again = ended.started()
    assertFalse(again.ended)
    assertEquals(setOf("a"), again.played)
    assertEquals(PlayQueue(queue.ids), ended.fromStart())
  }

  @Test
  fun movingOnNearTheEndCountsAsPlayedAndEarlierAsSkipped() {
    assertEquals(setOf("a", "b"), queue.leaving(atSec = 91, durationSec = 100).played)
    assertEquals(setOf("a"), queue.leaving(atSec = 90, durationSec = 100).played)
    assertEquals(setOf("a"), queue.leaving(atSec = null, durationSec = 100).played)
    assertEquals(setOf("a"), queue.leaving(atSec = 500, durationSec = null).played)
    assertEquals(setOf("a", "b"), queue.copy(ended = true).leaving(null, null).played)
  }

  @Test
  fun playLastGoesToTheEndAndPlayNextRightAfterTheCurrentVideo() {
    assertEquals(listOf("a", "b", "c", "d", "x", "y"), queue.addLast(listOf("x", "y")).ids)
    assertEquals(listOf("a", "b", "x", "y", "c", "d"), queue.addNext(listOf("x", "y")).ids)
    assertEquals("b", queue.addNext(listOf("x")).current)
    assertEquals(listOf("solo", "x"), PlayQueue(listOf("solo")).addNext(listOf("x")).ids)
    assertEquals("3 of 5", queue.addNext(listOf("x")).place("x"))
  }

  @Test
  fun whatIsQueuedAlreadyMovesInsteadOfBeingDoubled() {
    val last = queue.addLast(listOf("a"))
    assertEquals(listOf("b", "c", "d", "a"), last.ids)
    assertEquals("b", last.current)
    assertEquals("it plays again, so it is not played", emptySet<String>(), last.played)

    assertEquals(listOf("a", "b", "d", "c"), queue.addNext(listOf("d")).ids)
    assertEquals(listOf("b", "a", "c", "d"), queue.addNext(listOf("a", "a")).ids)
    assertEquals("the current video stays put", queue, queue.addLast(listOf("b")))
    assertEquals(listOf("a", "b", "c", "d", "x"), queue.addLast(listOf("b", "x")).ids)
  }

  @Test
  fun anAddedVideoWaitsAfterAnEndedQueue() {
    val ended = PlayQueue(listOf("a", "b"), index = 1).afterEnded().addLast(listOf("x"))
    assertTrue(ended.ended)
    assertTrue(ended.hasNext)
    val on = ended.step(1)!!
    assertEquals("x", on.current)
    assertFalse(on.ended)
  }

  @Test
  fun playNowStartsAVideoWithoutSkippingWhatWaits() {
    val now = queue.playNow(listOf("d"))!!
    assertEquals(listOf("a", "b", "d", "c"), now.ids)
    assertEquals("d", now.current)
    assertEquals("x", queue.playNow(listOf("x", "y"))!!.current)
    assertEquals(listOf("a", "b", "x", "y", "c", "d"), queue.playNow(listOf("x", "y"))!!.ids)
    assertEquals(listOf("b", "a", "c", "d"), queue.playNow(listOf("a"))!!.ids)
    assertNull("it plays already", queue.playNow(listOf("b")))
    assertNull(queue.playNow(emptyList()))
  }

  @Test
  fun movingAcrossThePlayingVideoKeepsItPlaying() {
    val earlier = queue.move("d", 0)!!
    assertEquals(listOf("d", "a", "b", "c"), earlier.ids)
    assertEquals("b", earlier.current)

    val again = queue.move("a", 3)!!
    assertEquals(listOf("b", "c", "d", "a"), again.ids)
    assertEquals("b", again.current)
    assertTrue(again.ids.indexOf("a") > again.index)

    assertNull("the playing video stays put", queue.move("b", 3))
    assertNull(queue.move("c", 2))
    assertNull(queue.move("c", 4))
    assertNull(queue.move("gone", 0))
  }

  @Test
  fun aHeldVideoKeepsItsSideWhenTheQueueMovesOn() {
    // d was held right after b while b played; now c plays.
    val next = queue.afterEnded()
    val target = next.heldTo("d", target = 2, ahead = true)
    assertEquals(listOf("a", "b", "c", "d"), (next.move("d", target) ?: next).ids)
    assertEquals("an earlier one stays earlier", 0, next.heldTo("d", target = 0, ahead = false))
    assertEquals("a is lifted out, so c is second", 2, next.heldTo("a", target = 1, ahead = true))
    assertEquals(1, next.heldTo("a", target = 3, ahead = false))
    assertEquals("never past the end", 3, next.heldTo("d", target = 9, ahead = true))
  }

  @Test
  fun removingAndClearingLeaveTheCurrentVideoPlaying() {
    val without = queue.remove("a")!!
    assertEquals(listOf("b", "c", "d"), without.ids)
    assertEquals("b", without.current)
    assertEquals(emptySet<String>(), without.played)
    assertNull(queue.remove("b"))
    assertNull(queue.remove("gone"))

    val cleared = queue.cleared()
    assertEquals(PlayQueue(listOf("b")), cleared)
    assertFalse(cleared.isQueue)
  }

  @Test
  fun undoBringsTheOrderBackAndLeavesWhatPlaysAlone() {
    val removed = queue.remove("d")!!
    assertEquals(queue, undone(queue, removed, back = false))

    val movedOn = removed.afterEnded()
    val restored = undone(queue, movedOn, back = false)
    assertEquals(queue.ids, restored.ids)
    assertEquals("c", restored.current)
    assertEquals("b finished in the meantime", setOf("a", "b"), restored.played)

    assertEquals(queue, undone(queue, queue.cleared(), back = false))
    val replayed = undone(queue, queue.addLast(listOf("a")), back = false)
    assertEquals(queue, replayed)
  }

  @Test
  fun undoGoesBackToTheOldVideoWhenAskedOrWhenTheNewOneWasNotQueued() {
    assertEquals(queue, undone(queue, queue.playNow(listOf("d")), back = true))
    assertEquals(queue, undone(queue, queue.playNow(listOf("x")), back = false))
    assertEquals(queue, undone(queue, null, back = false))
  }

  @Test
  fun undoingAnAddAfterTheEndKeepsTheQueueEnded() {
    val ended = PlayQueue(listOf("a", "b"), index = 1).afterEnded()
    assertEquals(ended, undone(ended, ended.addLast(listOf("x")), back = false))
    val added = ended.addLast(listOf("x"))
    assertTrue(undone(added, added.remove("x"), back = false).hasNext)
  }

  @Test
  fun requestsBecomeQueuesAndResumeSkipsTheEdges() {
    assertNull(PlayRequest(emptyList()).toQueue())
    assertEquals(
      PlayQueue(listOf("a", "b"), index = 1, folderId = 4),
      PlayRequest(listOf("a", "b"), 5, folderId = 4).toQueue(),
    )
    assertEquals(PlayQueue(listOf("a", "b"), index = 0), PlayRequest(listOf("a", "b", "a"), 2).toQueue())

    assertEquals(0, resumeAt(null, 600))
    assertEquals(0, resumeAt(4, 600))
    assertEquals(312, resumeAt(312, 600))
    assertEquals(0, resumeAt(597, 600))
    assertEquals(312, resumeAt(312, null))
  }
}
