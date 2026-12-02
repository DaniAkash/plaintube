package com.daniakash.plaintube.ui.motion

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.tan

private const val HALF_FIELD_OF_VIEW = 16f
private const val HALF_TURN_DEGREES = 180f

/** Radians, as the prototype's scenes use them, in the degrees graphicsLayer takes. */
fun degrees(radians: Float): Float = radians * HALF_TURN_DEGREES / PI.toFloat()

/** One world unit on screen, for a scene [height] tall seen from [cameraZ] through the prototype's 32 degree lens. */
fun dpPerUnit(height: Dp, cameraZ: Float): Dp = height / (2f * cameraZ * tan(degreesToRadians(HALF_FIELD_OF_VIEW)))

private fun degreesToRadians(degrees: Float): Float = degrees * PI.toFloat() / HALF_TURN_DEGREES

/** How much an object at depth [z] (negative is further away) is scaled when the camera sits at [cameraZ]. */
fun depthScale(cameraZ: Float, z: Float): Float = cameraZ / (cameraZ - z)

/** A scene camera: its height, its distance and the height it looks at, in world units. */
data class SceneCamera(val y: Float, val z: Float, val lookY: Float)

/** A world point on screen: its offset from the scene's centre in pixels and its depth scale. */
data class Projected(val x: Float, val y: Float, val scale: Float)

/** Where the world point ([x], [y], [z]) lands for a scene with [unitPx] pixels per world unit. */
fun SceneCamera.project(x: Float, y: Float, z: Float, unitPx: Float): Projected {
  val scale = depthScale(this.z, z)
  return Projected(x * unitPx * scale, (lookY - y) * unitPx * scale, scale)
}

/** The scene camera's distance as a graphicsLayer camera distance, so turns foreshorten as they do in the scene. */
fun Density.sceneCameraDistance(camera: SceneCamera, unit: Dp): Float = cameraDistanceFor(unit * camera.z)

/** A scene's x rotation (three.js radians, positive tips the top toward the camera) as graphicsLayer degrees. */
fun layerRotationX(radians: Float): Float = -degrees(radians)

/** A scene's y rotation (three.js radians, positive turns the right edge away) as graphicsLayer degrees. */
fun layerRotationY(radians: Float): Float = degrees(radians)

/** A scene's z rotation (three.js radians, positive is anticlockwise) as graphicsLayer degrees. */
fun layerRotationZ(radians: Float): Float = -degrees(radians)

/** Moves and scales a layer to where [at] projects, relative to where the layer is laid out (the scene's centre). */
fun GraphicsLayerScope.placeAt(at: Projected) {
  translationX = at.x
  translationY = at.y
  scaleX = at.scale
  scaleY = at.scale
}
