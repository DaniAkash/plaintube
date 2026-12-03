package com.daniakash.plaintube.components.player

import com.daniakash.plaintube.modules.playback.WatchOpening
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.modules.playback.started
import com.daniakash.plaintube.modules.playback.undone

/** Undo: the queue of [moment] comes back, and with [back] the player too, with the video that played then. */
internal fun PlayerSession.restore(moment: PlayerMoment, back: Boolean) {
  val now = saved.queue.value
  val target = moment.queue?.let { undone(it, now, back) }
  saved.set(target)
  if (target == null || (back && !moment.started)) {
    player?.pause()
    started.value = false
    place.value = moment.place
    return
  }
  val swapped = target.current != now?.current
  if (back || swapped) place.value = moment.place
  if (swapped || started.value != moment.started) {
    started.value = moment.started
    if (moment.started) load(target.current, from = null, autoplay = moment.playing) else player?.pause()
  }
}

/** Closes the player. A queue stays, stopped where it is; a single video is let go. */
internal fun PlayerSession.close() {
  val queue = saved.queue.value?.let(::leave)
  player?.pause()
  place.value = PlayerPlace.Closed
  started.value = false
  saved.set(queue?.takeIf { it.isQueue })
}

/** Closes the player and lets the queue go too, for deleting all data. */
internal fun PlayerSession.forget() {
  close()
  saved.set(null)
}

/** Docks the player; one that never started has nothing to dock, so its queue goes back to the slim bar. */
internal fun PlayerSession.dock() {
  if (place.value == PlayerPlace.Closed) return
  place.value = if (started.value) PlayerPlace.Docked else PlayerPlace.Closed
}

/** Opens the watch view afresh, on [tab] or the one that was open last. */
internal fun PlayerSession.openWatch(tab: WatchTab?) {
  place.value = PlayerPlace.Watching
  opening.value = WatchOpening(tab ?: opening.value.tab, opening.value.count + 1)
}

/** Opens the Queue tab. An open player keeps the places in its other lists. */
internal fun PlayerSession.openQueue() {
  if (shownQueue() == null) return
  if (place.value == PlayerPlace.Closed) openWatch(WatchTab.Queue)
  place.value = PlayerPlace.Watching
  opening.value = opening.value.let { it.copy(tab = WatchTab.Queue, atTabs = it.atTabs + 1) }
}
