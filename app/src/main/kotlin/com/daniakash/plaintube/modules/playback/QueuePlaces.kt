package com.daniakash.plaintube.modules.playback

/** Where every video stands in a queue of two or more, in words for any card or row. */
data class QueuePlaces(val index: Int, val open: Boolean, val positions: Map<String, Int>) {
  /** Whether [videoId] is still to come. */
  fun waits(videoId: String): Boolean = (positions[videoId] ?: -1) > index

  fun note(videoId: String): String? {
    val at = positions[videoId] ?: return null
    return when {
      at == index -> if (open) "Playing now" else "Queue stopped here"
      at < index -> "Earlier in queue"
      else -> "In queue, ${at + 1} of ${positions.size}"
    }
  }
}

/** [queue]'s places, or null when one video or none is open. */
fun queuePlaces(queue: PlayQueue?, open: Boolean): QueuePlaces? =
  queue?.takeIf { it.isQueue }?.let { QueuePlaces(it.index, open, it.ids.withIndex().associate { (i, id) -> id to i }) }
