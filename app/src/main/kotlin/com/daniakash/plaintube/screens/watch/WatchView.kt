package com.daniakash.plaintube.screens.watch

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.components.player.playerSize
import com.daniakash.plaintube.components.player.playerSlot
import com.daniakash.plaintube.modules.db.FolderEntity
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.ui.format.duration
import com.daniakash.plaintube.ui.format.timeAgo
import com.daniakash.plaintube.ui.icons.LucideChevronDown
import com.daniakash.plaintube.ui.icons.LucideClock
import com.daniakash.plaintube.ui.icons.LucideExternalLink
import com.daniakash.plaintube.ui.icons.LucideFolder
import com.daniakash.plaintube.ui.icons.LucideListPlus
import com.daniakash.plaintube.ui.icons.LucidePause
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.icons.LucideSkipBack
import com.daniakash.plaintube.ui.icons.LucideSkipForward
import com.daniakash.plaintube.ui.motion.PerspectiveQueue
import com.daniakash.plaintube.ui.motion.PerspectiveWatch
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.motion.queueStep
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

/** The dark band YouTube's player sits on. */
val StageInk = Color(0xFF0B0907)

private val EndShape = RoundedCornerShape(16.dp)
private val TitleStyle = displayStyle(weight = 700, size = 18.5f, lineHeight = 1.2f, tracking = (-0.01).em)
private val BottomCenter = TransformOrigin(0.5f, 1f)
private const val OPEN_TILT = 12f
private const val STEP_TURN = 28f
private const val STEP_DIM = 0.7f
private val SWIPE_TO_DOCK = 48.dp
private val TabsHeight = 55.dp
private val CoinSize = 36.dp
private val QueueRowHeight = 61.dp

/** The Queue tab without its rows: its buttons, headings and the video that plays. */
private val QueueHeadHeight = 260.dp
private val RowHeight = 78.dp

/** What the watch view can ask for. */
data class WatchActions(
  val onDock: () -> Unit,
  val onStep: (Int) -> Unit,
  val onTogglePlay: () -> Unit,
  val onReplay: () -> Unit,
  val onFromStart: () -> Unit,
  val onJump: (String) -> Unit,
  val onPlay: (String, Long?) -> Unit,
  val onAdd: (String) -> Unit,
  val onRemove: (String) -> Unit,
  val onMove: (String, Int) -> Unit,
  val onQueueFolder: (Long) -> Unit,
  val onClear: () -> Unit,
  val onSavePlaylist: () -> Unit,
  val onTab: (WatchTab) -> Unit,
  val onFile: (String, FolderEntity) -> Unit,
  val onCreator: (String) -> Unit,
  val onOpenInYouTube: (String) -> Unit,
  val onQueueInYouTube: () -> Unit,
  val onSaveToFolder: (String) -> Unit,
  val onToggleWatchLater: (String) -> Unit,
  val onAddToPlaylist: (String) -> Unit,
)

/**
 * The open player: YouTube's player on its dark stage, PlainTube's own controls under it, then the video's details and
 * tabs for the queue, the channel and its folders. [memory] is where that part is scrolled to. [openness] runs from 0
 * (hidden below) to 1; only the part under the player tilts with it.
 */
@Composable
fun WatchView(
  queue: PlayQueue,
  playing: Boolean,
  data: WatchData,
  memory: WatchMemory,
  now: Long,
  actions: WatchActions,
  openness: () -> Float,
  playerSlot: MutableState<Rect?>,
  modifier: Modifier = Modifier,
) {
  val colors = plainTubeColors
  Column(modifier.fillMaxSize().background(colors.bg)) {
    Box(Modifier.fillMaxWidth().background(StageInk).windowInsetsPadding(WindowInsets.statusBars)) {
      PlayerGlow(queue.current, Modifier.align(Alignment.BottomCenter))
      Column {
        Box(Modifier.playerSize().playerSlot(playerSlot))
        Spacer(Modifier.height(GLOW_BELOW))
      }
    }
    Column(
      Modifier.weight(1f).graphicsLayer {
        rotationX = OPEN_TILT * (1f - openness())
        transformOrigin = BottomCenter
        cameraDistance = cameraDistanceFor(PerspectiveWatch)
      },
    ) {
      Controls(queue, playing, actions)
      WatchBody(queue, playing, data, memory, now, actions, Modifier.weight(1f))
    }
  }
}

/** Where the tabs are in the watch view's column: after the one item with everything above them. */
internal const val TABS_ITEM = 1
internal const val TABS_KEY = "tabs"

@Composable
private fun WatchBody(
  queue: PlayQueue,
  playing: Boolean,
  data: WatchData,
  memory: WatchMemory,
  now: Long,
  actions: WatchActions,
  modifier: Modifier,
) {
  val rows = rememberTabRows(data.tab, data.source.creatorId, memory)
  val panel = rememberQueuePanel(queue, playing, data.tab == WatchTab.Queue, memory, actions.onMove)
  val haptics = LocalHapticFeedback.current
  val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  BoxWithConstraints(modifier) {
    val height =
      if (data.tab == WatchTab.Queue) QueueHeadHeight + QueueRowHeight * panel.blocks.rows
      else RowHeight * (rows?.size ?: 0)
    // A short list still reaches far enough down for its tabs to stay where another tab left them.
    val filler = (maxHeight - TabsHeight - height).coerceAtLeast(0.dp)
    LazyColumn(
      Modifier.fillMaxSize().dragsQueue(panel.drags) { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
      state = memory.list,
      contentPadding = PaddingValues(bottom = 22.dp + navigation),
    ) {
      item(key = "details") {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)) {
          if (queue.ended) EndNote(queue, data.upNext, actions)
          Details(queue, data, now, actions)
          SaveKeys(queue.current, data.inWatchLater, actions)
        }
      }
      stickyHeader(key = TABS_KEY) { WatchTabsBar(data, queue.ids.size, actions.onTab) }
      tabPanel(queue, data, rows, panel, now, actions)
      item(key = "filler") { Spacer(Modifier.height(filler)) }
    }
  }
}

@Composable
private fun SaveKeys(videoId: String, inWatchLater: Boolean, actions: WatchActions) {
  Row(
    Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Key("Playlist", onClick = { actions.onAddToPlaylist(videoId) }, size = KeySize.Small, icon = LucideListPlus)
    Key(
      "Watch later",
      onClick = { actions.onToggleWatchLater(videoId) },
      modifier = Modifier.semantics { stateDescription = if (inWatchLater) "Saved" else "Not saved" },
      style = if (inWatchLater) KeyStyle.Primary else KeyStyle.Default,
      size = KeySize.Small,
      icon = LucideClock,
    )
    Key("Folder", onClick = { actions.onSaveToFolder(videoId) }, size = KeySize.Small, icon = LucideFolder)
  }
}

@Composable
private fun Controls(queue: PlayQueue, playing: Boolean, actions: WatchActions) {
  val pull = remember { mutableFloatStateOf(0f) }
  val threshold = with(LocalDensity.current) { SWIPE_TO_DOCK.toPx() }
  Row(
    Modifier.fillMaxWidth()
      .draggable(
        rememberDraggableState { pull.floatValue += it },
        Orientation.Vertical,
        onDragStarted = { pull.floatValue = 0f },
        onDragStopped = { if (pull.floatValue > threshold) actions.onDock() },
      )
      .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      PlainIconButton(LucideChevronDown, "Dock the player", actions.onDock)
      PlainIconButton(LucideSkipBack, "Previous video", { actions.onStep(-1) }, enabled = queue.hasPrevious)
      PlainIconButton(if (playing) LucidePause else LucidePlay, if (playing) "Pause" else "Play", actions.onTogglePlay)
      PlainIconButton(LucideSkipForward, "Next video", { actions.onStep(1) }, enabled = queue.hasNext)
    }
    Key(
      "Open in YouTube",
      onClick = { actions.onOpenInYouTube(queue.current) },
      size = KeySize.Small,
      icon = LucideExternalLink,
    )
  }
}

@Composable
private fun EndNote(queue: PlayQueue, upNext: String?, actions: WatchActions) {
  val colors = plainTubeColors
  Column(
    Modifier.fillMaxWidth()
      .padding(bottom = 12.dp)
      .shadowS1(EndShape, colors)
      .background(colors.surface, EndShape)
      .padding(12.dp),
  ) {
    Text(
      "End of queue",
      style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
    )
    if (queue.isQueue) {
      Text(
        if (queue.hasNext) "Up next: ${upNext.orEmpty()}"
        else "All ${queue.ids.size} videos stay here until you clear them.",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
        color = colors.muted,
        modifier = Modifier.padding(top = 3.dp),
      )
    }
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      when {
        queue.hasNext ->
          Key("Play", { actions.onStep(1) }, style = KeyStyle.Primary, size = KeySize.Small, icon = LucidePlay)
        queue.isQueue -> Key("Play from the start", onClick = actions.onFromStart, size = KeySize.Small)
        else -> Key("Replay", onClick = actions.onReplay, size = KeySize.Small)
      }
      Key("Done", onClick = actions.onDock, size = KeySize.Small)
    }
  }
}

@Composable
private fun Details(queue: PlayQueue, data: WatchData, now: Long, actions: WatchActions) {
  val colors = plainTubeColors
  val row = data.current
  val video = row?.video
  val turn = remember(queue.current) { Animatable(if (queue.index == 0) 0f else 1f) }
  // A queue step turns the title block in from the side it came from.
  LaunchedEffect(queue.current) { turn.animateTo(0f, queueStep()) }
  Column(
    Modifier.graphicsLayer {
      rotationY = STEP_TURN * turn.value
      alpha = 1f - STEP_DIM * turn.value
      cameraDistance = cameraDistanceFor(PerspectiveQueue)
    },
  ) {
    Text(video?.title.orEmpty(), style = TitleStyle, modifier = Modifier.semantics { heading() })
    val sub =
      listOfNotNull(
        timeAgo(video?.publishedAt, now).ifEmpty { null },
        video?.durationSec?.takeIf { it > 0 }?.let(::duration),
        if (queue.isQueue) "${queue.index + 1} of ${queue.ids.size}" else null,
      )
    Text(
      sub.joinToString(", "),
      style = MaterialTheme.typography.bodySmall,
      color = colors.muted,
      modifier = Modifier.padding(top = 4.dp),
    )
    val creatorId = video?.creatorId
    Row(
      Modifier.fillMaxWidth().padding(top = 11.dp).clickable(enabled = creatorId != null, role = Role.Button) {
        creatorId?.let(actions.onCreator)
      },
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Until the next video is read its channel is not unknown, just not there yet.
      val name = if (row == null) "" else row.creatorName ?: UNKNOWN_CHANNEL
      if (row == null) Spacer(Modifier.size(CoinSize))
      else CreatorCoin(name, colors.folders.getValue(folderColorOf(row.creatorColor.orEmpty())), size = CoinSize)
      Column {
        Text(name, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp))
        Text(
          data.folderNames.joinToString(", ").ifEmpty { "No folder" },
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
          color = colors.muted,
        )
      }
    }
  }
}
