package com.daniakash.plaintube.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TIP_PER_DP = 0.22f
private const val TIP_MAX_DEG = 8f
private const val TIP_IDLE_MS = 90L
private const val REVEAL_ROTATION = -22f
private const val REVEAL_SHIFT_DP = 22
private val RevealOrigin = TransformOrigin(0.5f, 1f)

/** How far thumbnails tip with scroll speed, in degrees; 0 when nothing provides one. */
val LocalScrollTip = compositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }

/** The scroll speed tip for one list: connect [connection] to the list and provide [tilt] to its thumbnails. */
data class ScrollTip(val tilt: State<Float>, val connection: NestedScrollConnection)

/**
 * Scroll speed, in dp per frame times 0.22, clamped to 8 degrees, easing back to flat 90 ms after scrolling stops. Off
 * under reduced motion.
 */
@Composable
fun rememberScrollTip(): ScrollTip {
  val tilt = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val reduce = LocalReduceMotion.current
  return remember(tilt, density, reduce) {
    var settle: Job? = null
    val connection =
      object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
          if (reduce) return Offset.Zero
          val target = (-consumed.y / density.density * TIP_PER_DP).coerceIn(-TIP_MAX_DEG, TIP_MAX_DEG)
          settle?.cancel()
          settle = scope.launch {
            tilt.snapTo(target)
            delay(TIP_IDLE_MS)
            tilt.animateTo(0f, tiltOut())
          }
          return Offset.Zero
        }
      }
    ScrollTip(tilt.asState(), connection)
  }
}

/** A thumbnail tips back or forward with the list's scroll speed. */
fun Modifier.scrollTip(tilt: State<Float>): Modifier = graphicsLayer {
  rotationX = tilt.value
  cameraDistance = cameraDistanceFor(PerspectiveThumb)
}

/**
 * The first time [key] is placed, [content] swings up from below; it never replays for a key in [seen]. Items placed
 * during a fast fling, or under reduced motion, appear in place.
 */
@Composable
fun RevealOnce(
  key: Any,
  seen: MutableSet<Any>,
  fling: State<Float>,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val skip = key in seen || abs(fling.value) >= TIP_MAX_DEG || LocalReduceMotion.current
  val progress = remember(key) { Animatable(if (skip) 1f else 0f) }
  // Runs once per item to play its entrance; the seen set keeps recycled items from replaying it.
  LaunchedEffect(key) {
    seen += key
    progress.animateTo(1f, reveal(0))
  }
  Box(
    modifier.graphicsLayer {
      val k = 1f - progress.value
      if (k > 0f) {
        rotationX = REVEAL_ROTATION * k
        translationY = REVEAL_SHIFT_DP.dp.toPx() * k
        alpha = progress.value
        transformOrigin = RevealOrigin
        cameraDistance = cameraDistanceFor(PerspectiveReveal)
      }
    },
  ) {
    content()
  }
}
