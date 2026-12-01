package com.daniakash.plaintube.app

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.daniakash.plaintube.ui.motion.PerspectiveHost
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.motion.routeIn
import com.daniakash.plaintube.ui.motion.routeOut

private const val TURN_DEGREES = 16f
private const val TURN_DEPTH_SCALE = 1100f / 1270f
private val EnterShift = 46.dp
private val ExitShift = 36.dp

/** The prototype's 3D page turn: pages swing about their leading edge and sink back as they cross. */
@Composable
fun Modifier.pageTurn(direction: Int): Modifier {
  val transition = LocalNavAnimatedContentScope.current.transition
  val shown by
    transition.animateFloat(
      transitionSpec = { if (targetState == EnterExitState.Visible) routeIn() else routeOut() },
      label = "pageTurn",
    ) {
      if (it == EnterExitState.Visible) 1f else 0f
    }
  val entering = transition.targetState == EnterExitState.Visible
  val s = if (entering) direction.toFloat() else -direction.toFloat()
  // A page at rest gets no layer: a WebView (YouTube's player) inside a 3D layer draws the whole page black.
  if (!transition.isRunning && shown == 1f) return this
  return graphicsLayer {
    val k = 1f - shown
    rotationY = s * TURN_DEGREES * k
    translationX = s * (if (entering) EnterShift else ExitShift).toPx() * k
    val z = lerp(1f, TURN_DEPTH_SCALE, k)
    scaleX = z
    scaleY = z
    alpha = shown
    cameraDistance = cameraDistanceFor(PerspectiveHost)
    transformOrigin = TransformOrigin(pivotFractionX = if ((s >= 0f) == entering) 1f else 0f, pivotFractionY = 0.5f)
  }
}
