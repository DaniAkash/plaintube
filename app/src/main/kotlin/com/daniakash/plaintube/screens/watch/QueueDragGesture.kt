package com.daniakash.plaintube.screens.watch

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp

/** From the end of the list: where a touch drags at once, and where it means the remove button. */
private val GripZone = 46.dp
private val ButtonsZone = 82.dp

/** Lets a video be picked up in the list: at once by its grip, or by holding the rest of its row. */
fun Modifier.dragsQueue(drags: QueueDrags, onPickUp: () -> Unit): Modifier = onPlaced {
  drags.area.value = it
}
  .pointerInput(drags) {
    awaitEachGesture {
      val pointer = awaitPickUp(drags) ?: return@awaitEachGesture
      onPickUp()
      try {
        if (follow(drags, pointer)) drags.drop()
      } finally {
        // Also when the list goes away under the finger.
        drags.drag.value = null
      }
    }
  }

/** Waits for a touch that picks a row up; null when it turns out to be a tap, a scroll or a button. */
private suspend fun AwaitPointerEventScope.awaitPickUp(drags: QueueDrags): PointerId? {
  val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
  val fromEnd = size.width - down.position.x
  val grip = fromEnd < GripZone.toPx()
  val id = drags.rowAt(down.position.y)
  val picked =
    when {
      id == null -> false
      grip -> true.also { down.consume() }
      fromEnd < ButtonsZone.toPx() -> false
      else -> {
        // The row's own tap takes the touch down in this event, which is no reason to stop waiting for a hold.
        awaitPointerEvent(PointerEventPass.Final)
        awaitLongPressOrCancellation(down.id) != null
      }
    }
  return down.id.takeIf { picked && id != null && drags.pickUp(id, down.position.y) }
}

/** The queued video at [y] in the list that can be dragged, so not the one that plays. */
private fun QueueDrags.rowAt(y: Float): String? =
  spots().firstOrNull { y >= it.top && y < it.top + it.size }?.id?.takeIf { it != queue.value.current && y >= top }

/** Starts dragging [id]; false when the queue moved on while it was held, and it is gone or plays now. */
private fun QueueDrags.pickUp(id: String, y: Float): Boolean {
  val place = queue.value.ids.indexOf(id)
  val spot = spots().firstOrNull { it.id == id }
  if (place < 0 || place == queue.value.index || spot == null) return false
  finger.floatValue = y
  drag.value = QueueDrag(id, y - spot.top, place, ahead = place > queue.value.index, folded.value)
  return true
}

/** Follows the finger until it lifts; false when the touch was taken away. */
private suspend fun AwaitPointerEventScope.follow(drags: QueueDrags, pointer: PointerId): Boolean {
  while (true) {
    val changes = awaitPointerEvent(PointerEventPass.Initial).changes
    val change = changes.firstOrNull { it.id == pointer }
    val taken = change == null || change.isConsumed
    changes.forEach { it.consume() }
    if (change == null || taken || !change.pressed) return !taken
    drags.finger.floatValue = change.position.y
  }
}

private fun QueueDrags.drop() {
  val held = drag.value ?: return
  spots()
    .firstOrNull { it.id == held.id }
    ?.let { spot ->
      glide.floatValue = heldTop(held, spot.size) - spot.top
      gliding.value = held.id
    }
  drag.value = null
  onMove.value(held.id, held.target)
}
