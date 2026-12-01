package com.daniakash.plaintube.modules.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayQueueTest {
  private val folder = PlayQueue(listOf("a", "b", "c"), label = "Curiosity")

  @Test
  fun stepsForwardAndBackWithinTheQueue() {
    val second = folder.step(1)!!
    assertEquals("b", second.current)
    assertTrue(second.hasPrevious && second.hasNext)
    assertEquals("a", second.step(-1)!!.current)
    assertNull(folder.step(-1))
    assertNull(folder.jumpTo(7))
    assertEquals("c", folder.jumpTo(2)!!.current)
  }

  @Test
  fun aVideoEndingMovesOnAndTheLastOneEndsCleanly() {
    val next = folder.afterEnded()
    assertEquals("b", next.current)
    assertFalse(next.ended)

    val last = folder.jumpTo(2)!!.afterEnded()
    assertEquals("c", last.current)
    assertTrue(last.ended)
    assertEquals("one video on its own just ends", true, PlayQueue(listOf("solo")).afterEnded().ended)
  }

  @Test
  fun playNextGoesRightAfterTheCurrentVideoOnce() {
    val queued = PlayQueue(listOf("solo")).playNext("x")!!
    assertEquals(listOf("solo", "x"), queued.ids)
    assertEquals("your queue", queued.label)
    assertTrue(queued.isQueue)
    assertNull(queued.playNext("x"))

    assertEquals(listOf("a", "b", "x", "c"), folder.step(1)!!.playNext("x")!!.ids)
  }

  @Test
  fun queueingAFolderKeepsTheCurrentVideoFirst() {
    val queued = PlayQueue(listOf("b")).queueFolder(listOf("a", "b", "c"), "Curiosity")
    assertEquals(listOf("b", "a", "c"), queued.ids)
    assertEquals(0, queued.index)
    assertEquals("Curiosity", queued.label)
  }

  @Test
  fun requestsBecomeQueuesAndResumeSkipsTheEdges() {
    assertNull(PlayRequest(emptyList()).toQueue())
    assertEquals(
      PlayQueue(listOf("a", "b"), index = 1, folderId = 4),
      PlayRequest(listOf("a", "b"), 5, folderId = 4).toQueue(),
    )

    assertEquals(0, resumeAt(null, 600))
    assertEquals(0, resumeAt(4, 600))
    assertEquals(312, resumeAt(312, 600))
    assertEquals(0, resumeAt(597, 600))
    assertEquals(312, resumeAt(312, null))
  }
}
