package com.daniakash.plaintube.modules.playback

import androidx.room.withTransaction
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.QueueEntity
import com.daniakash.plaintube.modules.db.QueueVideoEntity

/** The saved queue, or null when there is none. Should its current video ever be missing, it starts at the first. */
suspend fun PlainTubeDatabase.readQueue(): PlayQueue? = withTransaction {
  val rows = queue.videos()
  val state = queue.state()
  val ids = rows.map { it.videoId }
  if (ids.isEmpty()) null
  else
    PlayQueue(
      ids,
      index = ids.indexOf(state?.currentVideoId).coerceAtLeast(0),
      folderId = state?.folderId,
      ended = state?.ended == true,
      played = rows.filter { it.played }.mapTo(mutableSetOf()) { it.videoId },
    )
}

/**
 * Saves [next] as the queue, or removes it when null, all or nothing. [before] is what is saved now: when only the
 * current video or the played marks differ, the order is left as it is.
 */
suspend fun PlainTubeDatabase.writeQueue(next: PlayQueue?, before: PlayQueue?) = withTransaction {
  if (next == null) {
    queue.clearVideos()
    queue.clearState()
    return@withTransaction
  }
  if (next.ids == before?.ids) {
    val changed = (next.played - before.played) + (before.played - next.played)
    changed.forEach { queue.setPlayed(it, it in next.played) }
  } else {
    queue.clearVideos()
    queue.insert(next.ids.mapIndexed { i, id -> QueueVideoEntity(id, position = i, played = id in next.played) })
  }
  queue.saveState(QueueEntity(currentVideoId = next.current, ended = next.ended, folderId = next.folderId))
}
