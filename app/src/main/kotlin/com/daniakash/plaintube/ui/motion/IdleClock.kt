package com.daniakash.plaintube.ui.motion

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

private const val NANOS_PER_SECOND = 1e9f

/** True while the open watch view covers the pages, so scenes under it stop their clocks. */
val LocalPagesCovered = compositionLocalOf { false }

/** A scene's clock runs only while the app is resumed, the scene is on screen, nothing covers it and motion is on. */
fun sceneClockRuns(resumed: Boolean, onScreen: Boolean, covered: Boolean, reduce: Boolean): Boolean =
  resumed && onScreen && !covered && !reduce

/** Seconds of scene time, advancing every frame while [running] and frozen where it was otherwise. */
@Composable
fun rememberIdleClock(running: Boolean): FloatState {
  val time = remember { mutableFloatStateOf(0f) }
  LaunchedEffect(running) {
    if (!running) return@LaunchedEffect
    val from = time.floatValue
    val origin = withInfiniteAnimationFrameNanos { it }
    while (true) {
      withInfiniteAnimationFrameNanos { time.floatValue = from + (it - origin) / NANOS_PER_SECOND }
    }
  }
  return time
}

/** A scene's clock, and the modifier that tells it whether the scene is on screen. */
data class SceneClock(val time: FloatState, val tracking: Modifier)

/** The idle clock for a scene, stopped when the scene scrolls away, the app pauses or the watch view covers it. */
@Composable
fun rememberSceneClock(): SceneClock {
  val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
  var onScreen by remember { mutableStateOf(false) }
  val running =
    sceneClockRuns(
      resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED),
      onScreen = onScreen,
      covered = LocalPagesCovered.current,
      reduce = LocalReduceMotion.current,
    )
  val time = rememberIdleClock(running)
  val tracking = remember { Modifier.onGloballyPositioned { onScreen = it.boundsInWindow().height > 0f } }
  return SceneClock(time, tracking)
}
