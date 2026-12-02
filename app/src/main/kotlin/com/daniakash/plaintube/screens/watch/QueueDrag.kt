package com.daniakash.plaintube.screens.watch

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.zIndex
import com.daniakash.plaintube.modules.playback.PlayQueue
import kotlin.math.roundToInt

private const val HELD_SCALE = 1.015f

private const val ROW_KEY = "queued "

/** The list key of the queued video [id]. */
internal fun rowKey(id: String) = ROW_KEY + id

/** The list key of the part with the video that plays. */
internal const val NOW_KEY = "queue now"

/** The queued video a list item shows, or null when it shows something else. */
internal fun queuedId(key: Any): String? = (key as? String)?.takeIf { it.startsWith(ROW_KEY) }?.removePrefix(ROW_KEY)

/**
 * The video being dragged, held [grab] pixels below its top. Lifting the finger now would move it to [target], [ahead]
 * of the video that plays or behind it. [folded] earlier videos stay folded away meanwhile. [stillAt] is where the
 * finger was when the queue moved on, until either moves again.
 */
data class QueueDrag(
  val id: String,
  val grab: Float,
  val target: Int,
  val ahead: Boolean,
  val folded: Int,
  val stillAt: Float? = null,
)

/**
 * Dragging in the Queue tab. [drag] is null while nothing is held and [finger] is where the finger is in the list.
 * [gliding] is the row let go last and [glide] how far it still is from its place. The gesture and the moves outlive a
 * recomposition, so they read the latest [queue], [folded] and [onMove].
 */
data class QueueDrags(
  val list: LazyListState,
  val queue: State<PlayQueue>,
  val folded: State<Int>,
  val onMove: State<(String, Int) -> Unit>,
  val drag: MutableState<QueueDrag?> = mutableStateOf(null),
  val finger: MutableFloatState = mutableFloatStateOf(0f),
  val gliding: MutableState<String?> = mutableStateOf(null),
  val glide: MutableFloatState = mutableFloatStateOf(0f),
  val area: MutableState<LayoutCoordinates?> = mutableStateOf(null),
)

/** Whether the row of [id] is held or gliding into its place, so that it moves by itself. */
internal fun QueueDrags.moves(id: String): Boolean = drag.value?.id == id || gliding.value == id

/** The bottom edge of the tabs, which cover the top of the list. */
internal val QueueDrags.top: Int
  get() = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == TABS_KEY }?.let { it.offset + it.size } ?: 0

internal val QueueDrags.bottom: Int
  get() = list.layoutInfo.viewportEndOffset

internal fun QueueDrags.spots(): List<QueueSpot> =
  list.layoutInfo.visibleItemsInfo.mapNotNull { item ->
    val id = if (item.key == NOW_KEY) queue.value.current else queuedId(item.key)
    id?.let { QueueSpot(it, item.offset, item.size) }
  }

/** Where the held row is drawn: under the finger, but never over the tabs or past the bottom. */
internal fun QueueDrags.heldTop(drag: QueueDrag, size: Int): Float {
  val lowest = (bottom - size).coerceAtLeast(top).toFloat()
  return (finger.floatValue - drag.grab).coerceIn(top.toFloat(), lowest)
}

/** Draws the row of [id] under the finger while it is held, then lets it glide into its place. */
fun Modifier.followsFinger(id: String, drags: QueueDrags): Modifier {
  val held = drags.drag.value?.takeIf { it.id == id }
  if (!drags.moves(id)) return this
  return zIndex(1f).layout { measurable, constraints ->
    val row = measurable.measure(constraints)
    layout(row.width, row.height) {
      val place = coordinates?.let { own -> drags.area.value?.localPositionOf(own, Offset.Zero)?.y }
      val shift = if (held == null) drags.glide.floatValue else drags.heldTop(held, row.height) - (place ?: 0f)
      row.placeWithLayer(0, if (place == null) 0 else shift.roundToInt()) {
        scaleX = HELD_SCALE
        scaleY = HELD_SCALE
      }
    }
  }
}
