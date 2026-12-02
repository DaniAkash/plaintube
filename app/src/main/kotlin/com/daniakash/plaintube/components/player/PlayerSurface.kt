package com.daniakash.plaintube.components.player

import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.daniakash.plaintube.modules.playback.PLAYER_MIN_DP
import com.daniakash.plaintube.modules.playback.isMostlyVisible
import com.daniakash.plaintube.modules.playback.playerHeightDp
import com.daniakash.plaintube.modules.playback.playerWidthDp

/** The activity's one player, created the first time a screen needs it. */
val LocalEmbedPlayer = staticCompositionLocalOf<Lazy<EmbedPlayer>?> { null }

/**
 * The activity's player, made on first use so YouTube is not contacted until a video is wanted. It pauses whenever the
 * activity stops: home, app switch or screen off.
 */
@Composable
fun rememberEmbedPlayer(): Lazy<EmbedPlayer> {
  val context = LocalContext.current
  val player = remember(context) { lazy { EmbedPlayer(context) } }
  DisposableEffect(player) { onDispose { if (player.isInitialized()) player.value.release() } }
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (player.isInitialized()) player.value.onHostStarted(false) }
  LifecycleEventEffect(Lifecycle.Event.ON_START) { if (player.isInitialized()) player.value.onHostStarted(true) }
  return player
}

/**
 * Shows the player's WebView here at its size floor, moving it from wherever it was without reloading; with [fill] it
 * takes all the space it is given instead, as in a picture-in-picture window. Keep it out of offscreen layers,
 * including a scroll container's stretch overscroll: WebView's GL drawing crashes the render thread inside one.
 */
@Composable
fun PlayerSurface(player: EmbedPlayer, modifier: Modifier = Modifier, fill: Boolean = false) {
  val view = player.webView
  val hidden = player.hidden
  // The surface leaving the screen is not a layout change the player can see, so report it here.
  DisposableEffect(player) { onDispose { player.onVisibilityChanged(false) } }
  key(view) {
    AndroidView(
      factory = { view.also { (it.parent as? ViewGroup)?.removeView(it) } },
      // WebView paints its background over the whole parent canvas unless clipped to its own bounds.
      modifier =
        modifier
          .then(if (fill) Modifier.fillAtLeastFloor() else Modifier.playerSize())
          .clipToBounds()
          .onGloballyPositioned { coords ->
            val full = Rect(coords.positionInWindow(), coords.size.toSize())
            player.onVisibilityChanged(isMostlyVisible(full, coords.boundsInWindow()))
            val bounds = full.roundToIntRect()
            if (bounds != player.windowBounds) player.windowBounds = bounds
          },
      update = { it.visibility = if (hidden) View.INVISIBLE else View.VISIBLE },
      onRelease = { (it.parent as? ViewGroup)?.removeView(it) },
    )
  }
}

/** All the space given, but never under 200 x 200 dp. */
private fun Modifier.fillAtLeastFloor(): Modifier = layout { measurable, constraints ->
  val floor = PLAYER_MIN_DP.dp.roundToPx()
  val width = maxOf(floor, if (constraints.hasBoundedWidth) constraints.maxWidth else floor)
  val height = maxOf(floor, if (constraints.hasBoundedHeight) constraints.maxHeight else floor)
  val placeable = measurable.measure(Constraints.fixed(width, height))
  layout(width, height) { placeable.place(0, 0) }
}

/** Full width at 16:9, never under 200 x 200 dp, measured on every layout pass so animations cannot shrink it. */
fun Modifier.playerSize(): Modifier = layout { measurable, constraints ->
  val available = if (constraints.hasBoundedWidth) constraints.maxWidth.toDp().value else PLAYER_MIN_DP
  val width = playerWidthDp(available).dp.roundToPx()
  val height = playerHeightDp(available).dp.roundToPx()
  val placeable = measurable.measure(Constraints.fixed(width, height))
  layout(width, height) { placeable.place(0, 0) }
}
