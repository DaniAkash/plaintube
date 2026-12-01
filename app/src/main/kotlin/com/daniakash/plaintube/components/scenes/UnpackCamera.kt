package com.daniakash.plaintube.components.scenes

import com.daniakash.plaintube.ui.motion.Projected
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.math.tan

private val Eye = Vec3(0f, 3f, 8.1f)
private val Target = Vec3(0f, 0.98f, 0f)
private const val HALF_FOV = 16f
private const val HALF_TURN = 180f

/** The unpacking's camera: up and in front of the box, looking down at it, as in the prototype. */
internal data class UnpackCamera(val forward: Vec3, val up: Vec3, val focal: Float, val targetDepth: Float) {
  /** Pixels per world unit at the box, the size pieces are laid out at before depth scales them. */
  val unitPx: Float
    get() = focal / targetDepth
}

internal fun unpackCamera(heightPx: Float): UnpackCamera {
  val toTarget = Target - Eye
  val depth = toTarget.length()
  val forward = toTarget / depth
  return UnpackCamera(
    forward = forward,
    up = Vec3(0f, -forward.z, forward.y),
    focal = heightPx / (2f * tan(HALF_FOV * PI.toFloat() / HALF_TURN)),
    targetDepth = depth,
  )
}

internal fun UnpackCamera.project(p: Vec3): Projected {
  val d = p - Eye
  val depth = d dot forward
  val s = focal / depth
  return Projected(d.x * s, -(d dot up) * s, targetDepth / depth)
}

private operator fun Vec3.minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)

private operator fun Vec3.div(k: Float) = Vec3(x / k, y / k, z / k)

private infix fun Vec3.dot(o: Vec3) = x * o.x + y * o.y + z * o.z

private fun Vec3.length() = sqrt(this dot this)
