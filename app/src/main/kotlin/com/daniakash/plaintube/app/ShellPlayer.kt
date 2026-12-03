package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.components.feedback.Snackbars
import com.daniakash.plaintube.components.player.CantPlayPrompt
import com.daniakash.plaintube.components.player.Dock
import com.daniakash.plaintube.components.player.DockActions
import com.daniakash.plaintube.components.player.EmbedPlayer
import com.daniakash.plaintube.components.player.FullscreenEffect
import com.daniakash.plaintube.components.player.PictureInPictureEffect
import com.daniakash.plaintube.components.player.PlayerController
import com.daniakash.plaintube.components.player.PlayerLayer
import com.daniakash.plaintube.components.player.PlayerSlots
import com.daniakash.plaintube.components.player.QueueBar
import com.daniakash.plaintube.components.player.rememberPlayerController
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.components.sheets.Sheets
import com.daniakash.plaintube.components.video.HandoffList
import com.daniakash.plaintube.components.video.LocalHandoffList
import com.daniakash.plaintube.components.video.LocalQueuePlaces
import com.daniakash.plaintube.components.video.LocalVideoMenu
import com.daniakash.plaintube.components.video.UNKNOWN_TITLE
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.modules.handoff.openInYouTube
import com.daniakash.plaintube.modules.handoff.youTubeUrl
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayKind
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.QueuePlaces
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.modules.playback.place
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.screens.watch.WatchActions
import com.daniakash.plaintube.screens.watch.WatchLayer
import com.daniakash.plaintube.ui.motion.LocalPagesCovered
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** Stops whatever is playing and forgets the queue; the shell provides it. */
val LocalStopPlayback = staticCompositionLocalOf<() -> Unit> { {} }

/** Whether a video plays right now; the shell provides it. */
val LocalVideoPlaying = compositionLocalOf { false }

/**
 * The shell's player: its controller, video sheets and queue actions (all null without a library, as in shell-only
 * tests), where videos stand in the queue, and the play entry point every screen uses.
 */
data class ShellPlayer(
  val controller: PlayerController?,
  val video: VideoActions?,
  val queue: QueueActions?,
  val places: State<QueuePlaces?>,
  val play: (PlayRequest) -> Unit,
)

/**
 * Connects play requests from every screen to the one player, or to the YouTube app handoff when the user chose to open
 * videos there. Requests still reach any outer [LocalPlayQueue] listener first, so tests can see what was asked.
 */
@Composable
fun rememberShellPlayer(
  player: Lazy<EmbedPlayer>?,
  sheets: Sheets,
  navigator: Navigator,
  snackbars: Snackbars,
): ShellPlayer {
  val graph = LocalAppGraph.current ?: return rememberNoPlayer()
  val controller = rememberPlayerController(player, graph.library, graph.queue)
  val settings by remember(graph) { graph.settings.appSettings() }.collectAsStateWithLifecycle(null)
  val outer by rememberUpdatedState(LocalPlayQueue.current)
  val route = remember { mutableStateOf<(PlayRequest) -> Unit>({}) }
  val play = remember {
    { request: PlayRequest ->
      outer(request)
      route.value(request)
    }
  }
  val queueActions = remember(controller, graph, snackbars) { queueActions(controller, graph.queue, snackbars) }
  val video = rememberVideoActions(graph.library, controller, queueActions, sheets, navigator, snackbars, play)
  val openInApp = settings?.openInYouTubeApp == true
  val embed = player?.takeIf { it.isInitialized() }?.value
  PictureInPictureEffect(controller, embed, settings?.pictureInPicture == true)
  val current = controller.queue?.current
  val playing by
    remember(graph, current) { current?.let { graph.library.feed().observeRow(it) } ?: flowOf(null) }
      .collectAsStateWithLifecycle(null)
  FullscreenEffect(embed?.fullscreen, wide = playing?.video?.isShort != true)
  if (embed != null) {
    val context = LocalContext.current
    CantPlayPrompt(
      videoId = embed.status.videoId,
      errorCode = embed.status.errorCode,
      sheets = sheets,
      onOpenInYouTube = { id ->
        youTubeUrl(listOf(id))?.let { openInYouTube(context, it) } ?: snackbars.show(CANNOT_OPEN, null)
      },
      onClear = embed::clearError,
    )
  }
  // The route reads the latest controller and setting when a request arrives, not when the screen was drawn.
  SideEffect {
    route.value = { request ->
      // "Queue all" only adds, so there is nothing to open in the YouTube app.
      val onlyQueues = request.kind != PlayKind.Video && controller.places.value != null
      if (openInApp && !onlyQueues) video.handoff(request, false) else queueActions.play(request)
    }
  }
  return ShellPlayer(controller, video, queueActions, controller.places, play)
}

@Composable
private fun rememberNoPlayer(): ShellPlayer {
  val play = LocalPlayQueue.current
  return remember(play) { ShellPlayer(null, null, null, mutableStateOf(null), play) }
}

/** Gives every screen under [content] the one player: what it can ask for, and what its queue holds. */
@Composable
fun ProvidePlayer(shellPlayer: ShellPlayer, content: @Composable () -> Unit) {
  CompositionLocalProvider(
    LocalPlayQueue provides shellPlayer.play,
    LocalStopPlayback provides { shellPlayer.controller?.forget?.invoke() },
    LocalVideoPlaying provides (shellPlayer.controller?.playing == true),
    LocalQueuePlaces provides shellPlayer.places,
    LocalVideoMenu provides (shellPlayer.video?.openMenu ?: {}),
    LocalHandoffList provides (shellPlayer.video?.handoffList ?: {}),
    LocalPagesCovered provides (shellPlayer.controller?.watching == true),
    content = content,
  )
}

/** The watch view, wired to the queue, navigation and snackbars. */
@Composable
fun ShellWatch(
  controller: PlayerController,
  video: VideoActions?,
  queue: QueueActions,
  slots: PlayerSlots,
  navigator: Navigator,
  snackbars: Snackbars,
  modifier: Modifier = Modifier,
  now: () -> Long = System::currentTimeMillis,
) {
  val library = appGraph.library
  val scope = rememberCoroutineScope()
  val sheets = LocalSheets.current
  val actions =
    WatchActions(
      onDock = controller.dock,
      onStep = controller.step,
      onTogglePlay = controller.togglePlay,
      onReplay = controller.replay,
      onFromStart = queue.fromStart,
      onJump = queue.jump,
      onPlay = { id, folderId -> queue.play(PlayRequest(listOf(id), folderId = folderId)) },
      onAdd = queue.addLast,
      onRemove = queue.remove,
      onMove = queue.move,
      onQueueFolder = { id -> scope.launch { queue.addAll(library.videos().idsInFolder(id)) } },
      onTab = controller.showTab,
      onFile = { creatorId, folder ->
        scope.launch {
          library.folders().addCreators(listOf(FolderCreatorEntity(folder.id, creatorId)))
          controller.showTab(WatchTab.Folder(folder.id))
          snackbars.show("Added to ${folder.name}") {
            scope.launch { library.folders().removeCreator(folder.id, creatorId) }
          }
        }
      },
      onClear = queue.clear,
      onSavePlaylist = { PlaylistDeps(library, sheets, snackbars, scope).save(controller.queue?.ids.orEmpty()) },
      onCreator = { id ->
        controller.dock()
        navigator.go(Creator(id))
      },
      onOpenInYouTube = { id -> video?.handoff(PlayRequest(listOf(id)), true) },
      onQueueInYouTube = {
        controller.queue?.let { video?.handoffList(HandoffList("Open queue in YouTube", it.ids, it.index)) }
      },
      onSaveToFolder = { id -> video?.saveToFolder(id) },
      onToggleWatchLater = { id -> video?.toggleWatchLater(id) },
      onAddToPlaylist = { id -> video?.addToPlaylist(id) },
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
fun ShellDock(shellPlayer: ShellPlayer, slots: PlayerSlots, modifier: Modifier = Modifier) {
  val controller = shellPlayer.controller ?: return
  val queue = controller.queue ?: return
  val library = appGraph.library
  val row by
    remember(library, queue.current) { library.feed().observeRow(queue.current) }.collectAsStateWithLifecycle(null)
  val subtitle = listOfNotNull(queue.place(queue.current).takeIf { queue.isQueue }, row?.creatorName).joinToString(", ")
  Dock(
    title = row?.video?.title.orEmpty(),
    subtitle = subtitle,
    playing = controller.playing,
    slot = slots.dock,
    actions =
      DockActions(
        onExpand = controller.expand,
        onTogglePlay = controller.togglePlay,
        onNext = if (queue.hasNext) ({ controller.step(1) }) else null,
        onOpenInYouTube = { shellPlayer.video?.handoff(PlayRequest(listOf(queue.current)), true) },
        onClose = shellPlayer.queue?.close ?: {},
        onOpenQueue = controller.openQueue.takeIf { queue.isQueue },
      ),
    modifier = modifier,
  )
}

/** The bar that keeps a queue while the player is closed, for the shell to put above the tabs. */
@Composable
fun ShellQueueBar(shellPlayer: ShellPlayer, slots: PlayerSlots, modifier: Modifier = Modifier) {
  val controller = shellPlayer.controller ?: return
  val queue = controller.queue ?: return
  val library = appGraph.library
  val row by
    remember(library, queue.current) { library.feed().observeRow(queue.current) }.collectAsStateWithLifecycle(null)
  QueueBar(
    place = queue.place(queue.current),
    title = row?.video?.title?.ifBlank { UNKNOWN_TITLE }.orEmpty(),
    slot = slots.bar,
    onPlay = controller.togglePlay,
    onOpenQueue = controller.openQueue,
    modifier = modifier,
  )
}

/**
 * Everything the player draws above the pages: the watch view and the player itself, which sits over its slot, or fills
 * the window while the app is a picture-in-picture window ([inPip]).
 */
@Composable
fun ShellPlayerLayers(
  shellPlayer: ShellPlayer,
  slots: PlayerSlots,
  player: Lazy<EmbedPlayer>?,
  navigator: Navigator,
  snackbars: Snackbars,
  inPip: Boolean = false,
) {
  val controller = shellPlayer.controller ?: return
  val queue = shellPlayer.queue ?: return
  ShellWatch(controller, shellPlayer.video, queue, slots, navigator, snackbars)
  if (controller.docked || controller.watching) {
    PlayerLayer(
      player?.takeIf { it.isInitialized() }?.value,
      slots,
      controller.docked,
      fill = inPip,
      onPlay = controller.togglePlay.takeUnless { controller.started },
    )
  }
}
