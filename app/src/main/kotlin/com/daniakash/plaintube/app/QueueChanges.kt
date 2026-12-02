package com.daniakash.plaintube.app

import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.cleared
import com.daniakash.plaintube.modules.playback.move
import com.daniakash.plaintube.modules.playback.place
import com.daniakash.plaintube.modules.playback.remove
import com.daniakash.plaintube.ui.format.plural

internal fun QueueDeps.add(id: String, what: String, change: PlayQueue.() -> PlayQueue) {
  val before = player.now()
  val queue = before.queue ?: return play(PlayRequest(listOf(id)))
  if (id == queue.current) return
  val next = queue.change()
  player.change(next)
  snackbars.offer("$what, ${next.place(id)}", listOf(undo(before, back = false)))
}

internal fun QueueDeps.remove(id: String) {
  val before = player.now()
  player.change(before.queue?.remove(id) ?: return)
  snackbars.offer("Removed from the queue", listOf(undo(before, back = false)))
}

/** Moves [id] to place [target]; crossing the video that plays changes whether it will play, so that is said. */
internal fun QueueDeps.move(id: String, target: Int) {
  val before = player.now()
  val queue = before.queue
  val next = queue?.move(id, target) ?: return
  player.change(next)
  crossed(id, queue, next)?.let { snackbars.offer(it, listOf(undo(before, back = false))) }
}

private fun crossed(id: String, queue: PlayQueue, next: PlayQueue): String? {
  val ahead = next.ids.indexOf(id) > next.index
  return when {
    ahead == queue.ids.indexOf(id) > queue.index -> null
    ahead -> "Plays again, ${next.place(id)}"
    else -> "Moved to Earlier. It won't play."
  }
}

internal fun QueueDeps.clear() {
  val before = player.now()
  val queue = before.queue?.takeIf { it.isQueue } ?: return
  player.change(queue.cleared())
  snackbars.offer("Cleared ${plural(queue.ids.size - 1, "video")}", listOf(undo(before, back = false)))
}

internal fun QueueDeps.close() {
  val before = player.now()
  player.close()
  val what = if (before.queue?.isQueue == true) "Player closed. Queue kept." else "Player closed"
  snackbars.offer(what, listOf(undo(before, back = true)))
}
