package com.daniakash.plaintube.ui.motion

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val TILT_LIMIT = 0.5f
private const val TILT_RANGE_RADIANS = 0.7f
private const val RECENTRE_SHARE = 0.01f
private const val NANOS_PER_SECOND = 1e9f
private const val MAX_STEP_SECONDS = 0.05f
private const val PRESS_TILT_X = 9f
private const val PRESS_TILT_Y = 11f
private const val HALF = 0.5f

/** How far the phone has turned from [neutral], in the prototype's pointer space: -0.5 to 0.5 each way. */
fun tiltFrom(rollPitch: Offset, neutral: Offset): Offset =
  Offset(
    ((rollPitch.x - neutral.x) / TILT_RANGE_RADIANS).coerceIn(-TILT_LIMIT, TILT_LIMIT),
    ((rollPitch.y - neutral.y) / TILT_RANGE_RADIANS).coerceIn(-TILT_LIMIT, TILT_LIMIT),
  )

/** The neutral angle drifts toward how the phone is held now, so any holding angle becomes flat again. */
fun recentre(neutral: Offset?, rollPitch: Offset): Offset =
  neutral?.let { it + (rollPitch - it) * RECENTRE_SHARE } ?: rollPitch

/**
 * The phone's tilt from the game rotation sensor, standing in for the prototype's pointer parallax, smoothed at [rate]
 * per second. Listens only while resumed and never under reduced motion; flat when the phone has no such sensor.
 */
@Composable
fun rememberTilt(rate: Float = PARALLAX_RATE): State<Offset> {
  val context = LocalContext.current
  val reduce = LocalReduceMotion.current
  val tilt = remember { mutableStateOf(Offset.Zero) }
  LifecycleResumeEffect(reduce, rate) {
    val sensors = context.getSystemService(SensorManager::class.java)
    val sensor = sensors?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    if (reduce || sensors == null || sensor == null) {
      tilt.value = Offset.Zero
      return@LifecycleResumeEffect onPauseOrDispose {}
    }
    val listener = tiltListener(rate) { tilt.value = it(tilt.value) }
    sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
    onPauseOrDispose { sensors.unregisterListener(listener) }
  }
  return tilt
}

private fun tiltListener(rate: Float, update: ((Offset) -> Offset) -> Unit): SensorEventListener =
  object : SensorEventListener {
    private val matrix = FloatArray(9)
    private val angles = FloatArray(3)
    private var neutral: Offset? = null
    private var last = 0L

    override fun onSensorChanged(event: SensorEvent) {
      SensorManager.getRotationMatrixFromVector(matrix, event.values)
      SensorManager.getOrientation(matrix, angles)
      val now = Offset(angles[2], angles[1])
      val base = recentre(neutral, now)
      neutral = base
      val dt = if (last == 0L) 0f else ((event.timestamp - last) / NANOS_PER_SECOND).coerceIn(0f, MAX_STEP_SECONDS)
      last = event.timestamp
      val target = tiltFrom(now, base)
      update { current -> Offset(approach(current.x, target.x, rate, dt), approach(current.y, target.y, rate, dt)) }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
  }

/** The lean toward a finger at [at] on a card of [size]: rotation about x then y, in degrees. */
fun pressTiltAngles(at: Offset, size: IntSize): Offset {
  if (size.width == 0 || size.height == 0) return Offset.Zero
  return Offset((HALF - at.y / size.height) * PRESS_TILT_X, (at.x / size.width - HALF) * PRESS_TILT_Y)
}

/**
 * A card that leans toward the finger while pressed and settles back on release, the touch version of the prototype's
 * mouse tilt. It never consumes the touch, lets go as soon as a scroll takes over, and stays flat under reduced motion.
 */
fun Modifier.pressTilt(): Modifier = this then PressTiltElement

private data object PressTiltElement : ModifierNodeElement<PressTiltNode>() {
  override fun create() = PressTiltNode()

  override fun update(node: PressTiltNode) = Unit

  override fun InspectorInfo.inspectableProperties() {
    name = "pressTilt"
  }
}

// Modifier.Node is a class by contract; it owns the lean animations for one card.
private class PressTiltNode : DelegatingNode(), LayoutModifierNode, CompositionLocalConsumerModifierNode {
  private val rx = Animatable(0f)
  private val ry = Animatable(0f)

  init {
    delegate(
      SuspendingPointerInputModifierNode {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
          if (currentValueOf(LocalReduceMotion)) return@awaitEachGesture
          coroutineScope.lean(rx, ry, pressTiltAngles(down.position, size))
          do {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val scrolled = event.changes.any { it.isConsumed && it.positionChanged() }
          } while (!scrolled && event.changes.any { it.pressed })
          coroutineScope.lean(rx, ry, null)
        }
      },
    )
  }

  override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
    val placeable = measurable.measure(constraints)
    return layout(placeable.width, placeable.height) {
      placeable.placeWithLayer(0, 0) {
        rotationX = rx.value
        rotationY = ry.value
        cameraDistance = cameraDistanceFor(PerspectiveReveal)
      }
    }
  }
}

private fun CoroutineScope.lean(rx: Animatable<Float, *>, ry: Animatable<Float, *>, angles: Offset?) {
  val spec = if (angles != null) tiltIn<Float>() else tiltOut()
  launch { rx.animateTo(angles?.x ?: 0f, spec) }
  launch { ry.animateTo(angles?.y ?: 0f, spec) }
}
