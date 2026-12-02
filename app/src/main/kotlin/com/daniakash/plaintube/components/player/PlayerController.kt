package com.daniakash.plaintube.components.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.PlaybackState
import com.daniakash.plaintube.modules.playback.QueuePlaces
import com.daniakash.plaintube.modules.playback.SavedQueue
import com.daniakash.plaintube.modules.playback.WatchOpening
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.modules.playback.fillDuration
import com.daniakash.plaintube.modules.playback.finishProgress
import com.daniakash.plaintube.modules.playback.isPlayingOrBuffering
import com.daniakash.plaintube.modules.playback.queuePlaces
import com.daniakash.plaintube.modules.playback.recordWatch
import com.daniakash.plaintube.modules.playback.saveProgress
import com.daniakash.plaintube.modules.playback.started

/** Where the player is: not on screen, above the tabs, or in the open watch view. */
enum class PlayerPlace {
  Closed,
  Docked,
  Watching,
}

/** The queue and the player at one moment, for Undo to come back to. */
data class PlayerMoment(val queue: PlayQueue?, val place: PlayerPlace, val playing: Boolean, val started: Boolean)

/**
 * The player and the queue it runs through. While the player is closed, [queue] is the one that is kept, if any.
 * [started] is false until the player has been given a video, which is when YouTube is first contacted. [places] says
 * where every video stands in the queue, and [opening] which list the watch view shows. [start] plays a queue's current
 * video where the user left it, [change] swaps the queue around the video that plays, and [restore] brings a moment
 * back, with the video that played then when asked to. [handOver] pauses for the YouTube app.
 */
data class PlayerController(
  val queue: PlayQueue?,
  val place: PlayerPlace,
  val playing: Boolean,
  val started: Boolean,
  val opening: WatchOpening,
  val places: State<QueuePlaces?>,
  val now: () -> PlayerMoment,
  val start: (PlayQueue, PlayerPlace) -> Unit,
  val change: (PlayQueue) -> Unit,
  val restore: (PlayerMoment, back: Boolean) -> Unit,
  val step: (Int) -> Unit,
  val togglePlay: () -> Unit,
  val replay: () -> Unit,
  val handOver: () -> Unit,
  val close: () -> Unit,
  val forget: () -> Unit,
  val dock: () -> Unit,
  val expand: () -> Unit,
  val openQueue: () -> Unit,
  val openWatch: (WatchTab?) -> Unit,
  val showTab: (WatchTab) -> Unit,
) {
  /** Playing in the dock above the tabs, with the app usable around it. */
  val docked: Boolean
    get() = queue != null && place == PlayerPlace.Docked

  /** The player is closed and a queue waits in the slim bar above the tabs. */
  val kept: Boolean
    get() = queue != null && place == PlayerPlace.Closed

  /** The watch view is open over the app. */
  val watching: Boolean
    get() = queue != null && place == PlayerPlace.Watching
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
  val place = remember { mutableStateOf(PlayerPlace.Closed) }
  val started = remember { mutableStateOf(false) }
  val opening = remember { mutableStateOf(WatchOpening()) }
  val session =
    remember(lazyPlayer, library, saved) { PlayerSession(lazyPlayer, library, saved, place, started, opening, scope) }
  // The saved queue is a file away; reading it starts with the app, not with a tap.
  LaunchedEffect(saved) { saved.whenLoaded {} }
  val queue = session.shownQueue()
  val places =
    remember(session) { derivedStateOf { queuePlaces(session.shownQueue(), open = place.value != PlayerPlace.Closed) } }
  // Only an existing player is read; the first video creates it, so YouTube is not contacted before that.
  val player = lazyPlayer?.takeIf { started.value || it.isInitialized() }?.value

  PlayerRecords(player, library, queue.takeIf { started.value }, now, onEnded = session::advance)

  return PlayerController(
    queue = queue,
    place = place.value,
    playing = started.value && player?.status?.playback?.isPlayingOrBuffering == true,
    started = started.value,
    opening = opening.value,
    places = places,
    now = session::moment,
    start = session::start,
    change = saved.set,
    restore = session::restore,
    step = session::step,
    togglePlay = session::toggle,
    replay = { saved.queue.value?.let { session.start(it.started(), place.value, from = 0) } },
    handOver = { session.player?.pause(forOutside = true) },
    close = session::close,
    forget = session::forget,
    dock = session::dock,
    expand = { if (place.value != PlayerPlace.Closed) place.value = PlayerPlace.Watching },
    openQueue = session::openQueue,
    openWatch = session::openWatch,
    showTab = { opening.value = opening.value.copy(tab = it) },
  )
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
