package com.daniakash.plaintube.components.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.ui.icons.LucideChevronUp
import com.daniakash.plaintube.ui.icons.LucideExternalLink
import com.daniakash.plaintube.ui.icons.LucideListPlay
import com.daniakash.plaintube.ui.icons.LucidePause
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.icons.LucideSkipForward
import com.daniakash.plaintube.ui.icons.LucideX
import com.daniakash.plaintube.ui.motion.PerspectiveTabs
import com.daniakash.plaintube.ui.motion.backOut
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS3

private val DockShape = RoundedCornerShape(18.dp)
private val TopEdge = TransformOrigin(0.5f, 0f)
private val SWIPE_TO_EXPAND = 40.dp
private const val POP_FROM_DEG = -70f
private const val POP_MS = 500
private const val POP_DELAY_MS = 60
private const val POP_OVERSHOOT = 1.4f

/**
 * What the dock can ask for; [onNext] is null when nothing is queued after this video, and the bar then offers the
 * YouTube app instead. With a queue, [onOpenQueue] takes the place of the expand arrow; the title still expands.
 */
data class DockActions(
  val onExpand: () -> Unit,
  val onTogglePlay: () -> Unit,
  val onNext: (() -> Unit)?,
  val onClose: () -> Unit,
  val onOpenInYouTube: () -> Unit,
  val onOpenQueue: (() -> Unit)? = null,
)

/**
 * The docked player above the tabs: a slot the player layer fills at full width less 6 dp a side (never under 200 dp
 * tall), and PlainTube's bar under it. Only the bar takes gestures: tap or swipe it up to open the full player.
 */
@Composable
fun Dock(
  title: String,
  subtitle: String,
  playing: Boolean,
  slot: MutableState<Rect?>,
  actions: DockActions,
  modifier: Modifier = Modifier,
) {
  val colors = plainTubeColors
  Column(
    modifier
      .fillMaxWidth()
      .padding(start = 6.dp, end = 6.dp, top = 6.dp)
      .shadowS3(DockShape, colors)
      .background(colors.surface, DockShape),
  ) {
    Box(Modifier.playerSize().playerSlot(slot))
    DockBar(title, subtitle, playing, actions)
  }
}

@Composable
private fun DockBar(title: String, subtitle: String, playing: Boolean, actions: DockActions) {
  val colors = plainTubeColors
  val pop = remember { Animatable(1f) }
  // The bar tips down into place each time the player docks.
  LaunchedEffect(Unit) {
    pop.snapTo(0f)
    pop.animateTo(1f, tween(POP_MS, POP_DELAY_MS, backOut(POP_OVERSHOOT)))
  }
  val pull = remember { mutableFloatStateOf(0f) }
  val threshold = with(LocalDensity.current) { SWIPE_TO_EXPAND.toPx() }
  Row(
    Modifier.fillMaxWidth()
      .graphicsLayer {
        rotationX = POP_FROM_DEG * (1f - pop.value)
        transformOrigin = TopEdge
        cameraDistance = cameraDistanceFor(PerspectiveTabs)
      }
      .draggable(
        rememberDraggableState { pull.floatValue += it },
        Orientation.Vertical,
        onDragStarted = { pull.floatValue = 0f },
        onDragStopped = { if (pull.floatValue < -threshold) actions.onExpand() },
      )
      .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      Modifier.weight(1f).clickable(role = Role.Button, onClick = actions.onExpand).semantics {
        contentDescription = "Expand player"
      },
    ) {
      Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
        color = colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    PlainIconButton(
      if (playing) LucidePause else LucidePlay,
      if (playing) "Pause" else "Play",
      actions.onTogglePlay,
      bare = true,
    )
    val next = actions.onNext
    if (next != null) PlainIconButton(LucideSkipForward, "Next video", next, bare = true)
    else PlainIconButton(LucideExternalLink, "Open in YouTube", actions.onOpenInYouTube, bare = true)
    val openQueue = actions.onOpenQueue
    if (openQueue != null) PlainIconButton(LucideListPlay, "Open queue", openQueue, bare = true)
    else PlainIconButton(LucideChevronUp, "Expand player", actions.onExpand, bare = true)
    PlainIconButton(LucideX, "Close player", actions.onClose, bare = true)
  }
}
