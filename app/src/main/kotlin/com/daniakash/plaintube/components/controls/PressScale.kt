package com.daniakash.plaintube.components.controls

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.daniakash.plaintube.ui.motion.press

/** Icon buttons shrink to 0.94 while pressed. */
const val PRESS_ICON = 0.94f

/** Keys shrink to 0.97 while pressed. */
const val PRESS_KEY = 0.97f

/** Chips and tabs shrink to 0.96 while pressed. */
const val PRESS_CHIP = 0.96f

/** The scale for a press that feels physical: [to] while pressed, 1 otherwise. */
@Composable
fun pressScaleOf(to: Float, source: InteractionSource): State<Float> {
  val pressed by source.collectIsPressedAsState()
  return animateFloatAsState(if (pressed) to else 1f, press(), label = "press")
}

/** Draws the content at [scale]. */
fun Modifier.scaledBy(scale: State<Float>): Modifier = graphicsLayer {
  scaleX = scale.value
  scaleY = scale.value
}
