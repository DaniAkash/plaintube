package com.daniakash.plaintube.screens.watch

import com.daniakash.plaintube.modules.playback.PlayQueue

/** How many earlier videos show before the rest is folded away. */
const val EARLIER_SHOWN = 2

/** One part of the Queue tab's list. */
sealed interface QueueBlock {
  data object EarlierHeading : QueueBlock

  data class Video(val id: String, val position: Int) : QueueBlock

  data object Now : QueueBlock

  data object UpNextHeading : QueueBlock

  data object NothingUpNext : QueueBlock
}

/**
 * The Queue tab's list for [queue], with its first [folded] videos left out. Each part is made when it is asked for, so
 * a queue of thousands costs no more than what is on screen.
 */
data class QueueBlocks(val queue: PlayQueue, val folded: Int) {
  private val hidden = folded.coerceIn(0, queue.index)
  private val earlier = if (queue.hasPrevious) 1 + queue.index - hidden else 0

  val rows: Int = queue.ids.size - 1 - hidden
  val size: Int = earlier + 2 + (queue.ids.lastIndex - queue.index).coerceAtLeast(1)

  operator fun get(i: Int): QueueBlock =
    when {
      i == 0 && earlier > 0 -> QueueBlock.EarlierHeading
      i < earlier -> video(hidden + i - 1)
      i == earlier -> QueueBlock.Now
      i == earlier + 1 -> QueueBlock.UpNextHeading
      queue.hasNext -> video(queue.index + i - earlier - 1)
      else -> QueueBlock.NothingUpNext
    }

  private fun video(position: Int) = QueueBlock.Video(queue.ids[position], position)
}

/** How many of the earlier videos are folded away unless [all] are wanted. */
fun foldedEarlier(queue: PlayQueue, all: Boolean): Int = if (all) 0 else (queue.index - EARLIER_SHOWN).coerceAtLeast(0)

/** A queued video on screen, in the list's own pixels. */
data class QueueSpot(val id: String, val top: Int, val size: Int)

/**
 * Where [dragged] belongs among the queue's other videos, [rest], with its row now at [top]: past every row whose
 * middle it covers. [spots] are the rows on screen in order, the dragged one where the list has it. Null when it stays
 * there.
 */
fun dropTarget(rest: List<String>, spots: List<QueueSpot>, dragged: String, top: Float): Int? {
  val at = spots.indexOfFirst { it.id == dragged }
  if (at < 0) return null
  val bottom = top + spots[at].size
  val above = spots.take(at).firstOrNull { top < it.top + it.size / 2f }
  val below = spots.drop(at + 1).lastOrNull { bottom > it.top + it.size / 2f }
  val place = if (above != null) rest.indexOf(above.id) else rest.indexOf(below?.id) + 1
  return place.takeIf { above != null && it >= 0 || above == null && it > 0 }
}

/** How fast the list scrolls with the finger at [y] near its edges, from -1 at [top] to 1 at [bottom]; 0 in between. */
fun edgePull(y: Float, top: Float, bottom: Float, edge: Float): Float =
  when {
    y < top + edge -> -(top + edge - y) / edge
    y > bottom - edge -> (y - bottom + edge) / edge
    else -> 0f
  }.coerceIn(-1f, 1f)
