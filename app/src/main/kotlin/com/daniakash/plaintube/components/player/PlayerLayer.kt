package com.daniakash.plaintube.components.player

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.daniakash.plaintube.app.tracePlayerFrame
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.modules.playback.PLAYER_MIN_DP
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.motion.dockIn
import com.daniakash.plaintube.ui.motion.watchExpand
import kotlin.math.max
import kotlin.math.roundToInt

private val StandIn = Color(0xFF0B0907)

/**
 * Where the watch view and the dock want the player, and where the slim queue bar is, in root coordinates; null until
 * each has been laid out.
 */
data class PlayerSlots(
  val watch: MutableState<Rect?> = mutableStateOf(null),
  val dock: MutableState<Rect?> = mutableStateOf(null),
  val bar: MutableState<Rect?> = mutableStateOf(null),
)

/** Reports this element's bounds to [slot], so the player layer can sit exactly over it. */
fun Modifier.playerSlot(slot: MutableState<Rect?>): Modifier = onGloballyPositioned { coords ->
  slot.value = Rect(coords.positionInRoot(), coords.size.toSize())
}

/**
 * The player's frame [progress] of the way from the watch slot to the dock slot. The back-out easing overshoots past
 * the dock, so width and height are held at [minPx] or more: the player never gets smaller than 200 x 200 dp.
 */
fun playerFrame(watch: Rect, dock: Rect, progress: Float, minPx: Float): Rect {
  val width = max(minPx, lerp(watch.width, dock.width, progress))
  val height = max(minPx, lerp(watch.height, dock.height, progress))
  return Rect(Offset(lerp(watch.left, dock.left, progress), lerp(watch.top, dock.top, progress)), Size(width, height))
}

/**
 * The one player, above the pages and the watch view. It moves between the watch view's slot and the dock's slot
 * without being re-parented, so playback never stops; it is only ever placed, never rotated, scaled or faded. In a
 * picture-in-picture window ([fill]) it takes the whole window over a black backdrop. [player] is null where there is
 * no WebView, as in tests, and a dark stand-in takes its place. Until the player has been given a video, [onPlay] is
 * set and a dark stage with a Play button waits there instead: no player exists, and YouTube is not contacted.
 */
@Composable
fun PlayerLayer(
  player: EmbedPlayer?,
  slots: PlayerSlots,
  docked: Boolean,
  modifier: Modifier = Modifier,
  fill: Boolean = false,
  onPlay: (() -> Unit)? = null,
) {
  val fresh = remember { mutableStateOf(true) }
  // The slots still hold where an earlier player was; this one waits until they are laid out again.
  SideEffect {
    if (fresh.value) {
      slots.watch.value = null
      slots.dock.value = null
      fresh.value = false
    }
  }
  val progress = remember { Animatable(if (docked) 1f else 0f) }
  // Moves the player between the two slots when it docks or expands.
  LaunchedEffect(docked) { progress.animateTo(if (docked) 1f else 0f, if (docked) dockIn() else watchExpand()) }
  Box(modifier.fillMaxSize().then(if (fill) Modifier.background(Color.Black) else Modifier)) {
    val place = Modifier.layout { measurable, constraints ->
      if (fill) {
        val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, constraints.maxHeight))
        return@layout layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
      }
      val watch = slots.watch.value
      val dock = slots.dock.value ?: watch
      val minPx = PLAYER_MIN_DP.dp.toPx()
      // Until a slot has been laid out there is nowhere to put the player, so it is not placed at all.
      val frame = if (watch != null && dock != null) playerFrame(watch, dock, progress.value, minPx) else dock
      val placeable = measurable.measure(Constraints(maxWidth = frame?.width?.roundToInt()?.coerceAtLeast(0) ?: 0))
      layout(constraints.maxWidth, constraints.maxHeight) {
        if (frame != null) placeable.place(frame.left.roundToInt(), frame.top.roundToInt())
      }
    }
    val density = LocalDensity.current.density
    val trace = Modifier.onGloballyPositioned { tracePlayerFrame(it.size.width / density, it.size.height / density) }
    if (onPlay != null) {
      Box(place.playerSize().background(StandIn), contentAlignment = Alignment.Center) {
        Key("Play", onPlay, style = KeyStyle.Primary, icon = LucidePlay)
      }
    } else if (player != null) {
      PlayerSurface(player, place.then(trace), fill = fill)
    } else {
      Box(place.playerSize().background(StandIn).semantics { contentDescription = "Video player" })
    }
  }
}
