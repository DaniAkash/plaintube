package com.daniakash.plaintube.components.scenes

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.motion.CAROUSEL_RATE
import com.daniakash.plaintube.ui.motion.LocalReduceMotion
import com.daniakash.plaintube.ui.motion.approach
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.flow.collectLatest

private val DragPerItem = 110.dp
private const val SETTLED = 0.001f
private const val NANOS_PER_SECOND = 1e9f
private const val MAX_STEP_SECONDS = 0.05f
private const val CURVE_KNEE = 1.3f
private const val CURVE_TAIL = 0.35f
private const val DEPTH_LIMIT = 2.4f
private const val TURN_LIMIT = 1.1f
private const val HIDDEN_FROM = 3.4f
private const val WINDOW = 3

/** How a carousel lays items out around the focused one, in world units and radians. */
data class CarouselCurve(val spacing: Float, val depth: Float, val turn: Float)

/** Where an item [d] places from the focus sits: x and z in world units, its turn in radians, and whether it shows. */
data class CarouselPose(val x: Float, val z: Float, val turn: Float, val shown: Boolean)

/** The prototype's carousel curve: items fan out, step back and turn away, and vanish 3.4 places out. */
fun CarouselCurve.poseAt(d: Float): CarouselPose {
  val ad = abs(d)
  return CarouselPose(
    x = sign(d) * min(ad, CURVE_KNEE) * spacing + sign(d) * max(0f, ad - CURVE_KNEE) * CURVE_TAIL,
    z = -min(ad, DEPTH_LIMIT) * depth,
    turn = (-d * turn).coerceIn(-TURN_LIMIT, TURN_LIMIT),
    shown = ad < HIDDEN_FROM,
  )
}

/** How focused an item [d] places away is: 1 at the centre, 0 one place out or further. */
fun focusAt(d: Float): Float = 1f - min(1f, abs(d))

/** Where a drag that started at [from] has got to after the finger moved [dragPx], one item per [perItemPx]. */
fun dragTarget(from: Float, dragPx: Float, perItemPx: Float, count: Int): Float =
  (from - dragPx / perItemPx).coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())

/** What one carousel item draws with: its index and the live offset from the focus (read it at draw time). */
data class CarouselItem(val index: Int, val offset: () -> Float, val focused: Boolean)

/**
 * The prototype's drag carousel: one item per 110 dp of drag, snapping to the nearest on release and settling at its 9
 * per second rate (at once under reduced motion). [index] is the focused item, owned by the caller; dragging reports
 * new focus through [onIndex]. Only items within three places are composed; the nearest draws on top.
 */
@Composable
fun Carousel(
  count: Int,
  index: Int,
  onIndex: (Int) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  item: @Composable BoxScope.(CarouselItem) -> Unit,
) {
  val reduce = LocalReduceMotion.current
  val perItem = with(LocalDensity.current) { DragPerItem.toPx() }
  var dragging by remember { mutableStateOf<Float?>(null) }
  val target = dragging ?: index.toFloat()
  val offset = rememberSettle(target, reduce)
  val centre by remember { derivedStateOf { offset.floatValue.roundToInt() } }
  val latest by rememberUpdatedState(index)
  BoxWithConstraints(
    modifier
      .semantics { contentDescription = label }
      .draggable(
        state =
          rememberDraggableState { delta ->
            val next = dragTarget(dragging ?: latest.toFloat(), delta, perItem, count)
            dragging = next
            if (next.roundToInt() != latest) onIndex(next.roundToInt())
          },
        orientation = Orientation.Horizontal,
        onDragStarted = { dragging = latest.toFloat() },
        onDragStopped = { dragging = null },
      ),
  ) {
    val window = (centre - WINDOW).coerceAtLeast(0)..(centre + WINDOW).coerceAtMost(count - 1)
    window
      .sortedByDescending { abs(it - centre) }
      .forEach { i -> item(CarouselItem(i, { i - offset.floatValue }, focused = i == index)) }
  }
}

@Composable
private fun rememberSettle(target: Float, reduce: Boolean): FloatState {
  val offset = remember { mutableFloatStateOf(target) }
  val latest = rememberUpdatedState(target)
  // A frame loop eases toward wherever the target moves, as the prototype's per-frame lerp does.
  LaunchedEffect(reduce) {
    snapshotFlow { latest.value }
      .collectLatest { goal ->
        if (reduce) {
          offset.floatValue = goal
          return@collectLatest
        }
        var last = withFrameNanos { it }
        while (abs(offset.floatValue - goal) > SETTLED) {
          withFrameNanos { now ->
            val dt = ((now - last) / NANOS_PER_SECOND).coerceAtMost(MAX_STEP_SECONDS)
            offset.floatValue = approach(offset.floatValue, goal, CAROUSEL_RATE, dt)
            last = now
          }
        }
        offset.floatValue = goal
      }
  }
  return offset
}
