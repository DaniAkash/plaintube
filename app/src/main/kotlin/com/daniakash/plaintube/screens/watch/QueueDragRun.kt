package com.daniakash.plaintube.screens.watch

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.heldTo
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private val EdgeZone = 64.dp
private val EdgeSpeed = 760.dp
private const val EDGE_RAMP_SEC = 0.7f
private const val MAX_FRAME_SEC = 0.05f
private const val NANOS = 1_000_000_000f
private const val GLIDE_MS = 180
private val HeldStill = 8.dp

/** Keeps a drag going: where the row would land, and the scrolling near the edges. Runs as long as the list shows. */
internal suspend fun QueueDrags.run(density: Density, calm: Boolean, onStep: () -> Unit) = coroutineScope {
  launch { keepTarget(with(density) { HeldStill.toPx() }, onStep) }
  launch { scrollAtEdges(density) }
  launch {
    snapshotFlow { gliding.value }
      .filterNotNull()
      .collectLatest {
        if (!calm) animate(glide.floatValue, 0f, animationSpec = tween(GLIDE_MS)) { left, _ -> glide.floatValue = left }
        gliding.value = null
      }
  }
}

private data class DragView(
  val drag: QueueDrag?,
  val finger: Float,
  val queue: PlayQueue,
  val layout: LazyListLayoutInfo,
)

/**
 * Follows the finger, the scrolling and the queue. When the queue moves on under a finger that stays still, the row
 * keeps its side of the video that plays: what was to play does not turn into an earlier one by itself.
 */
private suspend fun QueueDrags.keepTarget(still: Float, onStep: () -> Unit) {
  var queue = this.queue.value
  snapshotFlow { DragView(drag.value, finger.floatValue, this.queue.value, list.layoutInfo) }
    .collect { view ->
      val changed = queue !== view.queue
      queue = view.queue
      val held = view.drag ?: return@collect
      if (held.id == queue.current || held.id !in queue.ids) {
        drag.value = null
        return@collect
      }
      val stillAt = if (changed) view.finger else held.stillAt?.takeIf { abs(view.finger - it) <= still }
      val rest = queue.ids - held.id
      val found = if (stillAt == null) targetUnderFinger(held, rest) else null
      val target = found ?: queue.heldTo(held.id, held.target, held.ahead)
      val next = held.copy(target = target, ahead = target > rest.indexOf(queue.current), stillAt = stillAt)
      if (next == held) return@collect
      drag.value = next
      if (target == held.target) return@collect
      // The list would follow its first row to a new place otherwise.
      list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
      onStep()
    }
}

private fun QueueDrags.targetUnderFinger(held: QueueDrag, rest: List<String>): Int? {
  val spots = spots()
  val size = spots.firstOrNull { it.id == held.id }?.size ?: return null
  return dropTarget(rest, spots, held.id, heldTop(held, size))
}

/** Scrolls while the held row is near an edge: slow at first, then up to 760 dp a second the closer the finger is. */
private suspend fun QueueDrags.scrollAtEdges(density: Density) {
  val edge = with(density) { EdgeZone.toPx() }
  val speed = with(density) { EdgeSpeed.toPx() }
  val pull = {
    val end = bottom - list.layoutInfo.afterContentPadding.toFloat()
    if (drag.value == null) 0f else edgePull(finger.floatValue, top.toFloat(), end, edge)
  }
  // Scrolling up stops where the queue starts, so the tabs stay under the player.
  val canScroll = { by: Float ->
    if (by > 0) list.canScrollForward
    else list.firstVisibleItemIndex > TABS_ITEM || list.firstVisibleItemScrollOffset > 0
  }
  snapshotFlow { pull() != 0f }
    .collectLatest { near ->
      var ramp = 0f
      var last = if (near) withFrameNanos { it } else 0L
      while (near && pull().let { it != 0f && canScroll(it) }) {
        val now = withFrameNanos { it }
        val seconds = ((now - last) / NANOS).coerceAtMost(MAX_FRAME_SEC)
        ramp = (ramp + seconds / EDGE_RAMP_SEC).coerceAtMost(1f)
        list.dispatchRawDelta(pull() * speed * ramp * seconds)
        drag.value = drag.value?.copy(stillAt = null)
        last = now
      }
    }
}
