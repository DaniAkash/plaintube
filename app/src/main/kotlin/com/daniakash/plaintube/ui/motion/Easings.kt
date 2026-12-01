package com.daniakash.plaintube.ui.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import kotlin.math.PI
import kotlin.math.cos

/** The prototype's CSS ease, cubic-bezier(.2, .8, .2, 1). */
val EaseStandard: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** GSAP power2.in (cubic). */
val Power2In = Easing { t -> t * t * t }

/** GSAP power2.out (cubic). */
val Power2Out = Easing { t ->
  val u = 1f - t
  1f - u * u * u
}

/** GSAP power3.out (quartic). */
val Power3Out = Easing { t ->
  val u = 1f - t
  1f - u * u * u * u
}

/** GSAP sine.inOut. */
val SineInOut = Easing { t -> -(cos(PI.toFloat() * t) - 1f) / 2f }

/** GSAP back.out(s): overshoots by an amount set by [s]. */
fun backOut(s: Float) = Easing { t ->
  val u = t - 1f
  u * u * ((s + 1f) * u + s) + 1f
}

val BackOut14 = backOut(1.4f)
val BackOut16 = backOut(1.6f)
val BackOut18 = backOut(1.8f)
val BackOut24 = backOut(2.4f)

private const val BOUNCE_N = 7.5625f
private const val BOUNCE_D = 2.75f
private const val BOUNCE_1 = 1f / BOUNCE_D
private const val BOUNCE_2 = 2f / BOUNCE_D
private const val BOUNCE_2_MID = 1.5f / BOUNCE_D
private const val BOUNCE_3 = 2.5f / BOUNCE_D
private const val BOUNCE_3_MID = 2.25f / BOUNCE_D
private const val BOUNCE_4_MID = 2.625f / BOUNCE_D
private const val BOUNCE_2_FLOOR = 0.75f
private const val BOUNCE_3_FLOOR = 0.9375f
private const val BOUNCE_4_FLOOR = 0.984375f

private fun bounceArc(t: Float, mid: Float, floor: Float): Float {
  val u = t - mid
  return BOUNCE_N * u * u + floor
}

/** GSAP bounce.out (Penner). */
val BounceOut = Easing { t ->
  when {
    t < BOUNCE_1 -> BOUNCE_N * t * t
    t < BOUNCE_2 -> bounceArc(t, BOUNCE_2_MID, BOUNCE_2_FLOOR)
    t < BOUNCE_3 -> bounceArc(t, BOUNCE_3_MID, BOUNCE_3_FLOOR)
    else -> bounceArc(t, BOUNCE_4_MID, BOUNCE_4_FLOOR)
  }
}
