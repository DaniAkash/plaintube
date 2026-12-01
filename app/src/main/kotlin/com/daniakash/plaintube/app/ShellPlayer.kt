package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.components.feedback.Snackbars
import com.daniakash.plaintube.components.player.Dock
import com.daniakash.plaintube.components.player.DockActions
import com.daniakash.plaintube.components.player.EmbedPlayer
import com.daniakash.plaintube.components.player.PlayerController
import com.daniakash.plaintube.components.player.PlayerLayer
import com.daniakash.plaintube.components.player.PlayerSlots
import com.daniakash.plaintube.components.player.rememberPlayerController
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.screens.watch.WatchActions
import com.daniakash.plaintube.screens.watch.WatchLayer
import com.daniakash.plaintube.ui.format.plural
import kotlinx.coroutines.launch

/**
 * The shell's player: its queue controller (null without a library, as in shell-only tests) and the play entry point.
 */
data class ShellPlayer(val controller: PlayerController?, val play: (PlayRequest) -> Unit)

/**
 * Connects play requests from every screen to the one player. Requests still reach any outer [LocalPlayQueue] listener
 * first, so tests can see what was asked for.
 */
@Composable
fun rememberShellPlayer(player: Lazy<EmbedPlayer>?): ShellPlayer {
  val graph = LocalAppGraph.current
  val controller = graph?.let { rememberPlayerController(player, it.library) }
  val outer by rememberUpdatedState(LocalPlayQueue.current)
  val current by rememberUpdatedState(controller)
  val play = remember {
    { request: PlayRequest ->
      outer(request)
      current?.play?.invoke(request)
      Unit
    }
  }
  return ShellPlayer(controller, play)
}

/** The watch view, wired to the queue, navigation and snackbars. */
@Composable
fun ShellWatch(
  controller: PlayerController,
  slots: PlayerSlots,
  navigator: Navigator,
  snackbars: Snackbars,
  modifier: Modifier = Modifier,
  now: () -> Long = System::currentTimeMillis,
) {
  val library = appGraph.library
  val scope = rememberCoroutineScope()
  val queue = controller.queue
  val actions =
    WatchActions(
      onDock = controller.dock,
      onStep = { delta -> queue?.let { controller.jump(it.index + delta) } },
      onTogglePlay = controller.togglePlay,
      onReplay = controller.replay,
      onJump = controller.jump,
      onPlay = { id, folderId -> controller.play(PlayRequest(listOf(id), folderId = folderId)) },
      onPlayNext = { id ->
        snackbars.show(if (controller.playNext(id)) "Plays next" else "Already in your queue", null)
      },
      onQueueFolder = { summary ->
        scope.launch {
          val ids = library.videos().idsInFolder(summary.folder.id)
          controller.queueFolder(ids, summary.folder.name)
          snackbars.show("Queued ${plural(ids.count { it != queue?.current }, "video")}", null)
        }
      },
      onCreator = { id ->
        controller.dock()
        navigator.go(Creator(id))
      },
    )
  WatchLayer(
    controller,
    slots.watch,
    actions,
    remember { now() },
    modifier,
  )
}

/** The docked player's slot and bar, for the shell to put above the tabs while a video is docked. */
@Composable
fun ShellDock(controller: PlayerController, slots: PlayerSlots, modifier: Modifier = Modifier) {
  val queue = controller.queue ?: return
  val library = appGraph.library
  val row by
    remember(library, queue.current) { library.feed().observeRow(queue.current) }.collectAsStateWithLifecycle(null)
  val subtitle =
    listOfNotNull(row?.creatorName, if (queue.isQueue) "${queue.index + 1} of ${queue.ids.size}" else null)
      .joinToString(", ")
  Dock(
    title = row?.video?.title.orEmpty(),
    subtitle = subtitle,
    playing = controller.playing,
    slot = slots.dock,
    actions =
      DockActions(
        onExpand = controller.expand,
        onTogglePlay = controller.togglePlay,
        onNext = if (queue.hasNext) ({ controller.jump(queue.index + 1) }) else null,
        onClose = controller.close,
      ),
    modifier = modifier,
  )
}

/** Everything the player draws above the pages: the watch view and the player itself, which sits over its slot. */
@Composable
fun ShellPlayerLayers(
  controller: PlayerController,
  slots: PlayerSlots,
  player: Lazy<EmbedPlayer>?,
  navigator: Navigator,
  snackbars: Snackbars,
) {
  ShellWatch(controller, slots, navigator, snackbars)
  if (controller.queue != null) PlayerLayer(player?.takeIf { it.isInitialized() }?.value, slots, controller.docked)
}
