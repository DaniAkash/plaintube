package com.daniakash.plaintube.modules.playback

private const val EDGE_SEC = 5

/**
 * What is playing: [ids] in order, the one at [index] on now. [label] names a queue the user asked for (a folder, a
 * playlist); [folderId] is the folder a single video was opened from. [ended] is true once the last video finished.
 */
data class PlayQueue(
  val ids: List<String>,
  val index: Int = 0,
  val label: String = "",
  val folderId: Long? = null,
  val ended: Boolean = false,
) {
  val current: String
    get() = ids[index]

  val hasPrevious: Boolean
    get() = index > 0

  val hasNext: Boolean
    get() = index < ids.lastIndex

  /** More than one video, so the watch view lists what comes next. */
  val isQueue: Boolean
    get() = ids.size > 1
}

/** The queue a play request starts, or null when it names no video. */
fun PlayRequest.toQueue(): PlayQueue? =
  if (videoIds.isEmpty()) null else PlayQueue(videoIds, startIndex.coerceIn(0, videoIds.lastIndex), label, folderId)

/** The queue moved by [delta] videos, or null at either end. */
fun PlayQueue.step(delta: Int): PlayQueue? = jumpTo(index + delta)

/** The queue at video [target], or null when there is no such video. */
fun PlayQueue.jumpTo(target: Int): PlayQueue? =
  if (target in ids.indices && target != index) copy(index = target, ended = false) else null

/** What happens when the current video finishes: the next one, or the end of the queue. */
fun PlayQueue.afterEnded(): PlayQueue = step(1) ?: copy(ended = true)

/** Puts [videoId] right after the current video; null when it is already queued. */
fun PlayQueue.playNext(videoId: String): PlayQueue? =
  if (videoId in ids) null
  else
    copy(
      ids = ids.take(index + 1) + videoId + ids.drop(index + 1),
      label = label.ifEmpty { "your queue" },
      ended = false,
    )

/** Keeps the current video and queues [folderIds] (newest first) after it, named [name]. */
fun PlayQueue.queueFolder(folderIds: List<String>, name: String): PlayQueue =
  PlayQueue(listOf(current) + folderIds.filter { it != current }, index = 0, label = name, folderId = folderId)

/** Where to start a video: where the user left it, unless that was within five seconds of either end. */
fun resumeAt(savedSec: Int?, durationSec: Int?): Int {
  val saved = savedSec ?: return 0
  val nearEnd = durationSec != null && saved >= durationSec - EDGE_SEC
  return if (saved > EDGE_SEC && !nearEnd) saved else 0
}
