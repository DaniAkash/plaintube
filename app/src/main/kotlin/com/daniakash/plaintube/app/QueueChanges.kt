package com.daniakash.plaintube.app

import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.cleared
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
