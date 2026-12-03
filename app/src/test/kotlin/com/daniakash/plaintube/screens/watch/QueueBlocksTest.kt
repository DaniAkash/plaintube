package com.daniakash.plaintube.screens.watch

import com.daniakash.plaintube.modules.db.RunningTime
import com.daniakash.plaintube.modules.playback.PlayQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueBlocksTest {
  private val queue = PlayQueue(listOf("a", "b", "c", "d", "e", "f"), index = 3)

  private fun QueueBlocks.all() =
    List(size) { i ->
      when (val block = this[i]) {
        QueueBlock.EarlierHeading -> "Earlier"
        is QueueBlock.Video -> "${block.id}${block.position + 1}"
        QueueBlock.Now -> "NOW"
        QueueBlock.UpNextHeading -> "Next"
        QueueBlock.NothingUpNext -> "nothing"
      }
    }

  @Test
  fun theLastTwoEarlierVideosShowUntilAllAreAskedFor() {
    val folded = foldedEarlier(queue, all = false)
    assertEquals(1, folded)
    assertEquals(listOf("Earlier", "b2", "c3", "NOW", "Next", "e5", "f6"), QueueBlocks(queue, folded).all())
    assertEquals(
      listOf("Earlier", "a1", "b2", "c3", "NOW", "Next", "e5", "f6"),
      QueueBlocks(queue, foldedEarlier(queue, all = true)).all(),
    )
  }

  @Test
  fun eitherEndOfTheQueueSaysSo() {
    assertEquals(listOf("NOW", "Next", "b2", "c3"), QueueBlocks(PlayQueue(listOf("a", "b", "c")), 0).all())
    assertEquals(
      listOf("Earlier", "a1", "b2", "NOW", "Next", "nothing"),
      QueueBlocks(PlayQueue(listOf("a", "b", "c"), index = 2), 0).all(),
    )
  }

  @Test
  fun aRowBelongsPastEveryRowWhoseMiddleItCovers() {
    val rest = listOf("a", "b", "d")
    // b plays and is taller; c is the row being dragged.
    val spots = listOf(QueueSpot("a", 0, 60), QueueSpot("b", 60, 160), QueueSpot("c", 260, 60), QueueSpot("d", 320, 60))
    assertNull("still in its place", dropTarget(rest, spots, "c", 250f))
    assertEquals("behind d", 3, dropTarget(rest, spots, "c", 300f))
    assertEquals("before the one that plays", 1, dropTarget(rest, spots, "c", 139f))
    assertEquals("at the very start", 0, dropTarget(rest, spots, "c", 20f))
    assertNull("not on screen", dropTarget(rest, spots, "x", 20f))
  }

  @Test
  fun theListScrollsFasterTheCloserTheFingerIsToAnEdge() {
    assertEquals(0f, edgePull(500f, top = 100f, bottom = 1_000f, edge = 60f))
    assertEquals(-0.5f, edgePull(130f, top = 100f, bottom = 1_000f, edge = 60f))
    assertEquals(1f, edgePull(1_200f, top = 100f, bottom = 1_000f, edge = 60f))
  }

  @Test
  fun onlyTheRowsNearTheScreenAreRead() {
    assertEquals(0 until 40, queueWindow(first = 2, last = 9, size = 5_000))
    val middle = queueWindow(first = 2_500, last = 2_509, size = 5_000)
    assertTrue(2_500 in middle && 2_509 in middle && middle.count() <= 100)
    assertEquals("the same rows while scrolling a little", middle, queueWindow(2_505, 2_509, 5_000))
    assertEquals(4_960 until 5_000, queueWindow(first = 4_990, last = 4_999, size = 5_000))
    assertEquals(0 until 3, queueWindow(first = 0, last = 2, size = 3))
  }

  @Test
  fun theLengthOfWhatIsUpNextIsOnlyClaimedWhenKnown() {
    assertEquals("5 min", aheadTime(RunningTime(known = 2, seconds = 300), videos = 2))
    assertEquals("Over 5 min", aheadTime(RunningTime(known = 1, seconds = 300), videos = 2))
    assertEquals("", aheadTime(RunningTime(known = 0, seconds = null), videos = 2))
    assertEquals("", aheadTime(null, videos = 2))
  }
}
