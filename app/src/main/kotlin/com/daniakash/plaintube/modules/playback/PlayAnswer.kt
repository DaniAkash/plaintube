package com.daniakash.plaintube.modules.playback

/** What a play request leads to; no request ever drops a queued video. */
sealed interface PlayAnswer {
  /** Nothing was queued, so [queue] starts. */
  data class Start(val queue: PlayQueue) : PlayAnswer

  /** The video asked for is the current one already. */
  data object Show : PlayAnswer

  /** The player is closed or the queue has ended: [queue] starts at the video asked for and keeps the rest. */
  data class StartKept(val queue: PlayQueue) : PlayAnswer

  /** [videoIds] went to the end of [queue]. */
  data class Added(val queue: PlayQueue, val videoIds: List<String>) : PlayAnswer

  /** Nothing to add: the video asked for waits in the queue, or every one of a whole list is there. */
  data object AlreadyQueued : PlayAnswer
}

/**
 * The one rule for every tap on a video and every Play all, with [queue] as it is and the player [open] or closed. With
 * at most one video open the request plays. With a queue it adds to the end, but a tap while nothing else is on plays
 * at once. Null when the request names no video.
 */
fun answerTo(request: PlayRequest, queue: PlayQueue?, open: Boolean): PlayAnswer? {
  val asked = request.toQueue() ?: return null
  val kept = queue?.takeIf { it.isQueue }
  return when {
    request.kind != PlayKind.Video -> if (kept == null) PlayAnswer.Start(asked) else kept.withAll(asked.ids)
    open && queue?.current == asked.current -> PlayAnswer.Show
    kept == null -> PlayAnswer.Start(asked)
    !open || kept.ended -> PlayAnswer.StartKept(kept.startingAt(asked))
    asked.current in kept.ids -> PlayAnswer.AlreadyQueued
    else -> PlayAnswer.Added(kept.addLast(listOf(asked.current)), listOf(asked.current))
  }
}

/** [videoIds] added to the end, without those that are queued anywhere already. */
fun PlayQueue.withAll(videoIds: List<String>): PlayAnswer {
  val add = videoIds.distinct() - ids.toSet()
  return if (add.isEmpty()) PlayAnswer.AlreadyQueued else PlayAnswer.Added(addLast(add), add)
}

private fun PlayQueue.startingAt(asked: PlayQueue): PlayQueue {
  val next = playNow(listOf(asked.current)) ?: started()
  return next.copy(folderId = asked.folderId ?: folderId)
}
