package com.daniakash.plaintube.components.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.PlaybackState
import com.daniakash.plaintube.modules.playback.SavedQueue
import com.daniakash.plaintube.modules.playback.addNext
import com.daniakash.plaintube.modules.playback.afterEnded
import com.daniakash.plaintube.modules.playback.fillDuration
import com.daniakash.plaintube.modules.playback.finishProgress
import com.daniakash.plaintube.modules.playback.isPlayingOrBuffering
import com.daniakash.plaintube.modules.playback.jumpTo
import com.daniakash.plaintube.modules.playback.leaving
import com.daniakash.plaintube.modules.playback.queueFolder
import com.daniakash.plaintube.modules.playback.recordWatch
import com.daniakash.plaintube.modules.playback.resumePoint
import com.daniakash.plaintube.modules.playback.saveProgress
import com.daniakash.plaintube.modules.playback.started
import com.daniakash.plaintube.modules.playback.toQueue
import kotlinx.coroutines.launch

/**
 * The queue and what the user can do with it. [queue] is null while the player is closed; [expanded] is true while the
 * watch view is open, false while docked.
 */
data class PlayerController(
  val queue: PlayQueue?,
  val expanded: Boolean,
  val playing: Boolean,
  val play: (PlayRequest) -> Unit,
  val jump: (Int) -> Unit,
  val playNext: (String) -> Boolean,
  val queueFolder: (List<String>, String) -> Unit,
  val togglePlay: () -> Unit,
  val replay: () -> Unit,
  val close: () -> Unit,
  val dock: () -> Unit,
  val expand: () -> Unit,
) {
  /** Playing in the dock above the tabs, with the app usable around it. */
  val docked: Boolean
    get() = queue != null && !expanded

  /** The watch view is open over the app. */
  val watching: Boolean
    get() = queue != null && expanded
}

/**
 * Runs the queue on the activity's player ([lazyPlayer] is null where there is no WebView, as in tests): loads each
 * video where the user left it, records it in the history once it plays, saves progress and reported lengths, and moves
 * on when a video ends. The next video only starts by itself while the player is mostly on screen; [EmbedPlayer] holds
 * it until then.
 */
@Composable
fun rememberPlayerController(
  lazyPlayer: Lazy<EmbedPlayer>?,
  library: PlainTubeDatabase,
  saved: SavedQueue,
  now: () -> Long = System::currentTimeMillis,
): PlayerController {
  val scope = rememberCoroutineScope()
  val open = remember { mutableStateOf(false) }
  val expanded = remember { mutableStateOf(false) }
  val queue = saved.queue.value.takeIf { open.value }
  // Only an existing player is read; the first video creates it, so YouTube is not contacted before that.
  val player = lazyPlayer?.takeIf { queue != null || it.isInitialized() }?.value
  val session =
    Session(saved, open, expanded, player) { next, from ->
      saved.set(next)
      open.value = true
      val id = next.current
      scope.launch {
        val player = lazyPlayer?.value ?: return@launch
        val start = from ?: library.resumePoint(id)
        // Two quick plays race here; only the video still current may reach the player.
        if (saved.queue.value?.current == id) player.load(id, start)
      }
    }

  PlayerRecords(player, library, queue, now, onEnded = session::advance)

  return PlayerController(
    queue = queue,
    expanded = expanded.value,
    playing = player?.status?.playback?.isPlayingOrBuffering == true,
    play = { request -> saved.whenLoaded { session.play(request) } },
    jump = { index -> session.leaving()?.jumpTo(index)?.let { session.start(it, 0) } },
    playNext = session::playNext,
    queueFolder = { ids, name -> saved.queue.value?.let { saved.set(it.queueFolder(ids, name)) } },
    togglePlay = { session.toggle(player) },
    replay = { saved.queue.value?.let { session.start(it.started(), 0) } },
    close = {
      player?.pause()
      saved.set(null)
      open.value = false
      expanded.value = false
    },
    dock = { if (open.value) expanded.value = false },
    expand = { if (open.value) expanded.value = true },
  )
}

/**
 * The queue, whether the player is open, and how to start a video ([start] takes where to start, or null to resume).
 */
private data class Session(
  val saved: SavedQueue,
  val open: MutableState<Boolean>,
  val expanded: MutableState<Boolean>,
  val player: EmbedPlayer?,
  val start: (PlayQueue, Int?) -> Unit,
)

private fun Session.play(request: PlayRequest) {
  val next = request.toQueue() ?: return
  expanded.value = true
  start(next, null)
}

/** The queue as the current video is left, which near its end counts as played. */
private fun Session.leaving(): PlayQueue? {
  val queue = saved.queue.value ?: return null
  val status = player?.status?.takeIf { it.videoId == queue.current }
  return queue.leaving(status?.positionSec, status?.durationSec)
}

/** The video [endedId] finished: start the next one, or mark the queue ended. */
private fun Session.advance(endedId: String) {
  val current = saved.queue.value?.takeIf { open.value && it.current == endedId } ?: return
  val next = current.afterEnded()
  if (next.ended) saved.set(next) else start(next, 0)
}

/** Queues [id] after the current video, or plays it when nothing is playing; false when it was already queued. */
private fun Session.playNext(id: String): Boolean {
  val current = saved.queue.value?.takeIf { open.value }
  if (current == null) saved.whenLoaded { play(PlayRequest(listOf(id))) }
  else if (id !in current.ids) saved.set(current.addNext(listOf(id)))
  return current == null || id !in current.ids
}

private fun Session.toggle(player: EmbedPlayer?) {
  val current = saved.queue.value ?: return
  when {
    current.ended -> start(current.started(), 0)
    player?.status?.playback?.isPlayingOrBuffering == true -> player.pause()
    else -> player?.play()
  }
}

/** Keeps the library in step with what YouTube's player reports. */
@Composable
private fun PlayerRecords(
  player: EmbedPlayer?,
  library: PlainTubeDatabase,
  queue: PlayQueue?,
  now: () -> Long,
  onEnded: (String) -> Unit,
) {
  val status = player?.status ?: return
  val current = queue?.current
  val ended by rememberUpdatedState(onEnded)
  // The player is a WebView outside Compose; these follow its reports into the library.
  LaunchedEffect(status.videoId, status.playback) {
    val id = status.videoId
    if (id != null && id == current && status.playback == PlaybackState.Ended) {
      library.finishProgress(id)
      ended(id)
    }
  }
  LaunchedEffect(status.load, status.hasPlayed) {
    val id = status.videoId
    if (id != null && status.hasPlayed) library.recordWatch(id, now())
  }
  LaunchedEffect(status.videoId, status.durationSec) {
    val id = status.videoId ?: return@LaunchedEffect
    status.durationSec?.let { library.fillDuration(id, it) }
  }
  LaunchedEffect(status.videoId, status.positionSec) {
    val id = status.videoId ?: return@LaunchedEffect
    if (status.positionSec > 0 && status.playback != PlaybackState.Ended)
      library.saveProgress(id, status.positionSec, now())
  }
}
