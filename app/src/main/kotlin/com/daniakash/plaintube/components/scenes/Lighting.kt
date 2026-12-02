package com.daniakash.plaintube.components.scenes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val ShadowInk = Color(0xFF1E160E)
private const val SHADOW_MID_STOP = 0.6f
private const val SHADOW_MID_SHARE = 0.45f
private const val SQUASH = 0.5f
private const val DARK_LUMINANCE = 0.5f

/** Whether the scenes are drawn on the dark theme, where shadows and highlights take their dark values. */
@Composable @ReadOnlyComposable fun darkScene(): Boolean = plainTubeColors.bg.luminance() < DARK_LUMINANCE

/** The prototype's light or dark value for a scene effect. */
@Composable @ReadOnlyComposable fun sceneTone(light: Float, dark: Float): Float = if (darkScene()) dark else light

/**
 * A soft contact shadow on the floor under a scene object: a radial fade squashed by [squash] (2:1 by default), centred
 * in this element and as wide as it. It moves with its object, so carousels never leave a band on the floor.
 */
fun Modifier.contactShadow(opacity: Float, squash: Float = SQUASH): Modifier = drawBehind {
  scale(1f, squash, pivot = center) {
    drawCircle(
      Brush.radialGradient(
        0f to ShadowInk.copy(alpha = opacity),
        SHADOW_MID_STOP to ShadowInk.copy(alpha = opacity * SHADOW_MID_SHARE),
        1f to Color.Transparent,
        center = center,
        radius = size.width / 2f,
      ),
      radius = size.width / 2f,
      center = Offset(center.x, center.y),
    )
  }
}
