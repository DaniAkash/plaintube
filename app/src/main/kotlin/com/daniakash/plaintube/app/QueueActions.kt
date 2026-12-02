package com.daniakash.plaintube.app

import com.daniakash.plaintube.components.feedback.SnackAction
import com.daniakash.plaintube.components.feedback.Snackbars
import com.daniakash.plaintube.components.player.PlayerController
import com.daniakash.plaintube.components.player.PlayerMoment
import com.daniakash.plaintube.components.player.PlayerPlace
import com.daniakash.plaintube.modules.playback.PlayAnswer
import com.daniakash.plaintube.modules.playback.PlayKind
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.SavedQueue
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.modules.playback.addLast
import com.daniakash.plaintube.modules.playback.addNext
import com.daniakash.plaintube.modules.playback.answerTo
import com.daniakash.plaintube.modules.playback.firstTab
import com.daniakash.plaintube.modules.playback.fromStart
import com.daniakash.plaintube.modules.playback.jumpTo
import com.daniakash.plaintube.modules.playback.place
import com.daniakash.plaintube.modules.playback.playNow
import com.daniakash.plaintube.modules.playback.remove
import com.daniakash.plaintube.modules.playback.withAll
import com.daniakash.plaintube.ui.format.plural

/** What the user can do to the queue. Each says what happened, with Undo where something changed. */
data class QueueActions(
  val play: (PlayRequest) -> Unit,
  val addNext: (String) -> Unit,
  val addLast: (String) -> Unit,
  val addAll: (List<String>) -> Unit,
  val jump: (String) -> Unit,
  val remove: (String) -> Unit,
  val move: (String, Int) -> Unit,
  val clear: () -> Unit,
  val fromStart: () -> Unit,
  val close: () -> Unit,
)

internal data class QueueDeps(val player: PlayerController, val snackbars: Snackbars)

/** The queue's actions on [controller]. They wait until the saved queue is read, so none can replace it unseen. */
fun queueActions(controller: PlayerController, saved: SavedQueue, snackbars: Snackbars): QueueActions {
  val deps = QueueDeps(controller, snackbars)
  return QueueActions(
    play = { request -> saved.whenLoaded { deps.play(request) } },
    addNext = { id -> saved.whenLoaded { deps.add(id, "Plays next") { addNext(listOf(id)) } } },
    addLast = { id -> saved.whenLoaded { deps.add(id, "Plays last") { addLast(listOf(id)) } } },
    addAll = { ids -> saved.whenLoaded { deps.addAll(ids) } },
    jump = deps::jump,
    remove = deps::remove,
    move = deps::move,
    clear = deps::clear,
    fromStart = deps::fromStart,
    close = deps::close,
  )
}

internal fun QueueDeps.undo(before: PlayerMoment, back: Boolean) = SnackAction("Undo") { player.restore(before, back) }

private fun QueueDeps.offerPlayNow(ids: List<String>) = SnackAction("Play now") { playNow(ids) }

internal fun QueueDeps.play(request: PlayRequest) {
  val before = player.now()
  when (val answer = answerTo(request, before.queue, open = before.place != PlayerPlace.Closed)) {
    null -> Unit
    is PlayAnswer.Start -> {
      player.openWatch(firstTab(answer.queue))
      player.start(answer.queue, PlayerPlace.Watching)
    }
    PlayAnswer.Show -> if (before.place != PlayerPlace.Watching) player.openWatch(null)
    is PlayAnswer.StartKept -> {
      if (before.place != PlayerPlace.Watching) player.openWatch(WatchTab.Queue)
      player.start(answer.queue, PlayerPlace.Watching)
      snackbars.offer("Queue kept. This plays now.", listOf(undo(before, back = true)))
    }
    is PlayAnswer.Added -> added(request, answer, before)
    PlayAnswer.AlreadyQueued -> alreadyQueued(request, before.queue ?: return)
  }
}

private fun QueueDeps.added(request: PlayRequest, answer: PlayAnswer.Added, before: PlayerMoment) {
  player.change(answer.queue)
  val ids = answer.videoIds
  val what =
    when (request.kind) {
      PlayKind.Video -> "Added to the end, ${answer.queue.place(ids.single())}"
      PlayKind.All -> "Added ${plural(ids.size, "video")}"
      PlayKind.Shuffled -> "Added ${plural(ids.size, "video")}, shuffled"
    }
  snackbars.offer(what, listOf(offerPlayNow(ids), undo(before, back = false)))
}

private fun QueueDeps.alreadyQueued(request: PlayRequest, queue: PlayQueue) {
  val id = request.videoIds.getOrNull(request.startIndex) ?: return
  if (request.kind != PlayKind.Video) snackbars.offer("All of these are already in the queue", emptyList())
  else snackbars.offer("Already in the queue, ${queue.place(id)}", listOf(offerPlayNow(listOf(id))))
}

private fun QueueDeps.addAll(ids: List<String>) {
  val before = player.now()
  val request = PlayRequest(ids, kind = PlayKind.All)
  when (val answer = before.queue?.withAll(ids)) {
    null -> play(request)
    is PlayAnswer.Added -> added(request, answer, before)
    else -> alreadyQueued(request, before.queue)
  }
}

/** Starts [next] where the player is, or in the watch view when it was closed. */
private fun QueueDeps.startHere(next: PlayQueue, before: PlayerMoment) {
  if (before.place == PlayerPlace.Closed) player.openWatch(WatchTab.Queue)
  player.start(next, if (before.place == PlayerPlace.Closed) PlayerPlace.Watching else before.place)
}

private fun QueueDeps.playNow(ids: List<String>) {
  val before = player.now()
  val next = before.queue?.playNow(ids) ?: return
  startHere(next, before)
  val waiting = next.ids.lastIndex - next.index
  val what = if (waiting > 0) "Playing now. ${plural(waiting, "video")} up next." else "Playing now"
  snackbars.offer(what, listOf(undo(before, back = true)))
}

private fun QueueDeps.jump(id: String) {
  val before = player.now()
  val queue = before.queue ?: return
  val next = queue.jumpTo(queue.ids.indexOf(id)) ?: return
  startHere(next, before)
  val skipped = next.index - queue.index - 1
  snackbars.offer(
    if (skipped > 0) "Skipped ${plural(skipped, "video")}" else "Playing now",
    listOf(undo(before, back = true)),
  )
}

private fun QueueDeps.fromStart() {
  val before = player.now()
  val queue = before.queue ?: return
  player.start(queue.fromStart(), before.place)
  // Starting marks the video being left as played; from the start, nothing is.
  player.change(queue.fromStart())
  snackbars.offer("Playing from the start", listOf(undo(before, back = true)))
}
