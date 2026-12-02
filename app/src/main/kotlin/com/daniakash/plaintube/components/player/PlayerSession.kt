package com.daniakash.plaintube.components.player

import androidx.compose.runtime.MutableState
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.SavedQueue
import com.daniakash.plaintube.modules.playback.WatchOpening
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.modules.playback.afterEnded
import com.daniakash.plaintube.modules.playback.isPlayingOrBuffering
import com.daniakash.plaintube.modules.playback.leaving
import com.daniakash.plaintube.modules.playback.resumePoint
import com.daniakash.plaintube.modules.playback.started
import com.daniakash.plaintube.modules.playback.step
import com.daniakash.plaintube.modules.playback.withPlayed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What the queue's moves need: the saved queue, where the player is, and the player itself once there is one. [started]
 * turns true when the player is given a video, and false again when it closes; until then the queue is only shown.
 */
internal data class PlayerSession(
  val lazyPlayer: Lazy<EmbedPlayer>?,
  val library: PlainTubeDatabase,
  val saved: SavedQueue,
  val place: MutableState<PlayerPlace>,
  val started: MutableState<Boolean>,
  val opening: MutableState<WatchOpening>,
  val scope: CoroutineScope,
)

internal val PlayerSession.player: EmbedPlayer?
  get() = lazyPlayer?.takeIf { it.isInitialized() }?.value

private val PlayerSession.playing: Boolean
  get() = started.value && player?.status?.playback?.isPlayingOrBuffering == true

/** The queue the app shows: whatever the open player has, and without it only a real queue. */
internal fun PlayerSession.shownQueue(): PlayQueue? =
  saved.queue.value?.takeIf { it.isQueue || place.value != PlayerPlace.Closed }

internal fun PlayerSession.moment() = PlayerMoment(shownQueue(), place.value, playing, started.value)

/** Starts the current video of [next] with the player at [to]: at [from] seconds, or where the user left it. */
internal fun PlayerSession.start(next: PlayQueue, to: PlayerPlace, from: Int? = null) {
  saved.set(next.withPlayed(justPlayed()))
  place.value = to
  started.value = true
  load(next.current, from, autoplay = true)
}

/** The video being left, when the user saw nearly all of it. */
private fun PlayerSession.justPlayed(): String? {
  val old = saved.queue.value ?: return null
  return old.current.takeIf { it in leave(old).played }
}

internal fun PlayerSession.leave(queue: PlayQueue): PlayQueue {
  val status = player?.status?.takeIf { it.videoId == queue.current }
  return queue.leaving(status?.positionSec, status?.durationSec)
}

internal fun PlayerSession.load(id: String, from: Int?, autoplay: Boolean) {
  scope.launch {
    val target = lazyPlayer?.value ?: return@launch
    val start = from ?: library.resumePoint(id)
    // Two quick plays race here; only the video still current may reach the player.
    if (saved.queue.value?.current == id) target.load(id, start, autoplay)
  }
}

/** The next or previous video, from its start. */
internal fun PlayerSession.step(delta: Int) {
  saved.queue.value?.step(delta)?.let { start(it, place.value, from = 0) }
}

/** The video [endedId] finished: start the next one, or mark the queue ended. */
internal fun PlayerSession.advance(endedId: String) {
  val current = saved.queue.value?.takeIf { place.value != PlayerPlace.Closed && it.current == endedId } ?: return
  val next = current.afterEnded()
  if (next.ended) saved.set(next) else start(next, place.value, from = 0)
}

/**
 * Plays or pauses. A queue that was only kept starts where it stopped; after the end it plays what was added since, or
 * the last video again.
 */
internal fun PlayerSession.toggle() {
  val current = shownQueue() ?: return
  if (place.value == PlayerPlace.Closed) openWatch(WatchTab.Queue)
  when {
    current.ended && current.hasNext -> step(1)
    current.ended -> start(current.started(), place.value, from = 0)
    !started.value -> start(current.started(), place.value)
    playing -> player?.pause()
    else -> player?.play()
  }
}
