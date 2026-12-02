package com.daniakash.plaintube.modules.playback

private const val EDGE_SEC = 5

/** The last tenth of a video counts as played when the user moves on from it. */
private const val PLAYED_FROM = 0.9f

/**
 * What is playing: [ids] in order, each once, the one at [index] on now. [label] names a queue the user asked for (a
 * folder, a playlist); [folderId] is the folder it was opened from. [played] holds the videos played to the end, so an
 * earlier video outside it was skipped or left partway. [ended] is true once the current video finished with nothing
 * after it, until something else starts.
 */
data class PlayQueue(
  val ids: List<String>,
  val index: Int = 0,
  val label: String = "",
  val folderId: Long? = null,
  val ended: Boolean = false,
  val played: Set<String> = emptySet(),
) {
  val current: String
    get() = ids[index]

  val hasPrevious: Boolean
    get() = index > 0

  val hasNext: Boolean
    get() = index < ids.lastIndex

  /** More than one video; a single open video is not a queue yet. */
  val isQueue: Boolean
    get() = ids.size > 1
}

/** The queue a play request starts, or null when it names no video. */
fun PlayRequest.toQueue(): PlayQueue? {
  val first = videoIds.getOrNull(startIndex.coerceIn(0, videoIds.lastIndex.coerceAtLeast(0))) ?: return null
  val ids = videoIds.distinct()
  return PlayQueue(ids, ids.indexOf(first), label, folderId)
}

/** Where [videoId] stands, in words: "3 of 5". */
fun PlayQueue.place(videoId: String): String = "${ids.indexOf(videoId) + 1} of ${ids.size}"

/** The queue moved by [delta] videos, or null at either end. */
fun PlayQueue.step(delta: Int): PlayQueue? = jumpTo(index + delta)

/** The queue at video [target], or null when there is no such video. What is in between stays where it is. */
fun PlayQueue.jumpTo(target: Int): PlayQueue? =
  if (target in ids.indices && target != index) copy(index = target).started() else null

/** The current video starts, so it is not played any more and the queue has not ended. */
fun PlayQueue.started(): PlayQueue = copy(ended = false, played = played - current)

/** The user is about to move on from the current video, [atSec] into it: near its end it counts as played. */
fun PlayQueue.leaving(atSec: Int?, durationSec: Int?): PlayQueue {
  val length = durationSec ?: 0
  val nearEnd = length > 0 && (atSec ?: 0) > length * PLAYED_FROM
  return if (ended || nearEnd) copy(played = played + current) else this
}

/** What happens when the current video finishes: the next one, or the end of the queue. Nothing leaves the queue. */
fun PlayQueue.afterEnded(): PlayQueue {
  val done = copy(played = played + current)
  return done.step(1) ?: done.copy(ended = true)
}

/** Every video again, from the first. */
fun PlayQueue.fromStart(): PlayQueue = copy(index = 0, ended = false, played = emptySet())

/** Where to start a video: where the user left it, unless that was within five seconds of either end. */
fun resumeAt(savedSec: Int?, durationSec: Int?): Int {
  val saved = savedSec ?: return 0
  val nearEnd = durationSec != null && saved >= durationSec - EDGE_SEC
  return if (saved > EDGE_SEC && !nearEnd) saved else 0
}
