package com.daniakash.plaintube.ui.motion

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.exp

val PerspectiveHost = 1100.dp
val PerspectiveWatch = 1200.dp
val PerspectiveSheet = 1000.dp
val PerspectiveSortDeck = 900.dp
val PerspectiveQueue = 800.dp
val PerspectiveReveal = 760.dp
val PerspectiveThumb = 700.dp
val PerspectiveFolderCard = 600.dp
val PerspectiveTabs = 500.dp
val PerspectiveNote = 800.dp
val PerspectiveTile = 500.dp
val PerspectiveToast = 500.dp

/** Per-second rate equal to a lerp of 0.06 per frame at 60 fps. */
const val PARALLAX_RATE = 3.71f

/** Per-second rate equal to a lerp of 0.07 per frame at 60 fps. */
const val PARALLAX_RATE_COVER = 4.35f

const val CAROUSEL_RATE = 9f

private const val SKIA_UNITS_PER_INCH = 72f

/** CSS perspective as graphicsLayer cameraDistance, which Skia measures in units of 72 pixels. */
fun Density.cameraDistanceFor(perspective: Dp): Float = perspective.toPx() / SKIA_UNITS_PER_INCH

/** Frame-rate independent version of the prototype's per-frame lerp. */
fun approach(current: Float, target: Float, rate: Float, dt: Float): Float =
  current + (target - current) * (1f - exp(-rate * dt))

/** Progress of one timeline segment that starts at [start] and lasts [dur], eased. */
fun seg(t: Float, start: Float, dur: Float, easing: Easing = LinearEasing): Float =
  easing.transform(((t - start) / dur).coerceIn(0f, 1f))
