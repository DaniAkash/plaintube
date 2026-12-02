package com.daniakash.plaintube.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

private fun Modifier.cssShadow(shape: Shape, y: Int, blur: Int, spread: Int, color: Color) =
  dropShadow(shape, Shadow(radius = blur.dp, color = color, spread = spread.dp, offset = DpOffset(0.dp, y.dp)))

/** Resting cards and buttons. */
fun Modifier.shadowS1(shape: Shape, colors: PlainTubeColors) =
  cssShadow(shape, y = 1, blur = 2, spread = 0, color = colors.shadowNear)
    .cssShadow(shape, y = 2, blur = 8, spread = -2, color = colors.shadowNear)

/** Raised cards and thumbnails. */
fun Modifier.shadowS2(shape: Shape, colors: PlainTubeColors) =
  cssShadow(shape, y = 1, blur = 2, spread = 0, color = colors.shadowNear)
    .cssShadow(shape, y = 10, blur = 24, spread = -10, color = colors.shadowFar)

/** Floating surfaces: sort cards, large covers. */
fun Modifier.shadowS3(shape: Shape, colors: PlainTubeColors) =
  cssShadow(shape, y = 2, blur = 6, spread = 0, color = colors.shadowNear)
    .cssShadow(shape, y = 26, blur = 50, spread = -18, color = colors.shadowFar)

/** The primary glow under main buttons. */
fun Modifier.primaryGlow(shape: Shape, colors: PlainTubeColors) =
  cssShadow(shape, y = 1, blur = 2, spread = 0, color = colors.shadowNear)
    .cssShadow(shape, y = 10, blur = 22, spread = -10, color = colors.primary)
