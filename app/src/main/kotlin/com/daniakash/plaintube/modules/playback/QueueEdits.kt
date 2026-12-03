package com.daniakash.plaintube.modules.playback

/** Puts [add] in order right after the current video; what was queued already moves there. */
fun PlayQueue.addNext(add: List<String>): PlayQueue =
  add(add) { rest, moved ->
    val after = rest.indexOf(current) + 1
    rest.take(after) + moved + rest.drop(after)
  }

/** Puts [add] in order at the end; what was queued already moves there. */
fun PlayQueue.addLast(add: List<String>): PlayQueue = add(add) { rest, moved -> rest + moved }

private fun PlayQueue.add(add: List<String>, place: (List<String>, List<String>) -> List<String>): PlayQueue {
  val moved = add.distinct() - current
  if (moved.isEmpty()) return this
  return ordered(place(ids - moved.toSet(), moved)).copy(played = played - moved.toSet())
}

/** Moves [videoIds] right after the current video and starts the first, so nothing that waits is skipped. */
fun PlayQueue.playNow(videoIds: List<String>): PlayQueue? =
  if (current in videoIds || videoIds.isEmpty()) null else addNext(videoIds).step(1)

/** Takes [videoId] out, or null for the current video and for one that is not queued. */
fun PlayQueue.remove(videoId: String): PlayQueue? =
  if (videoId == current || videoId !in ids) null else ordered(ids - videoId).copy(played = played - videoId)

/**
 * Moves [videoId] to position [target], or null when nothing would change. The current video keeps playing and cannot
 * be moved; a video put above it will not play, one put below it plays again.
 */
fun PlayQueue.move(videoId: String, target: Int): PlayQueue? {
  val from = ids.indexOf(videoId)
  val stays = videoId == current || target == from
  if (from < 0 || stays || target !in ids.indices) return null
  return ordered(ids.toMutableList().apply { add(target, removeAt(from)) })
}

/**
 * [target] for a [videoId] that is to stay [ahead] of the current video, or behind it, whichever video plays by now. A
 * video can end while the user still holds another one.
 */
fun PlayQueue.heldTo(videoId: String, target: Int, ahead: Boolean): Int {
  // Where the current video is once the held one is lifted out.
  val current = if (ids.indexOf(videoId) < index) index - 1 else index
  val side = if (ahead) target.coerceAtLeast(current + 1) else target.coerceAtMost(current)
  return side.coerceIn(0, ids.lastIndex)
}

/** Empties the queue around the current video. */
fun PlayQueue.cleared(): PlayQueue = copy(ids = listOf(current), index = 0, played = played.intersect(setOf(current)))

/** The same videos in another order, or with some added or gone; the current video stays current. */
private fun PlayQueue.ordered(next: List<String>): PlayQueue = copy(ids = next, index = next.indexOf(current))

/**
 * Undo: the queue as it was [before]. What plays now keeps playing, unless [back] asks for the video that played then
 * or the old queue does not hold the new one.
 */
fun undone(before: PlayQueue, now: PlayQueue?, back: Boolean): PlayQueue {
  val index = if (back || now == null) -1 else before.ids.indexOf(now.current)
  if (now == null || index < 0) return before
  val played = (before.played + now.played).intersect(before.ids.toSet())
  return before.copy(
    index = index,
    ended = now.ended && index == before.ids.lastIndex,
    played = if (now.current in now.played) played else played - now.current,
  )
}

/** Marks [videoId] as played to the end when it is queued and not the one that plays now. */
fun PlayQueue.withPlayed(videoId: String?): PlayQueue =
  if (videoId == null || videoId == current || videoId !in ids) this else copy(played = played + videoId)
