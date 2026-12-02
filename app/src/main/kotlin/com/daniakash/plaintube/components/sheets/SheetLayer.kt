package com.daniakash.plaintube.components.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.daniakash.plaintube.ui.motion.PerspectiveSheet
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.motion.scrimFade
import com.daniakash.plaintube.ui.motion.sheetIn
import com.daniakash.plaintube.ui.motion.sheetOut
import com.daniakash.plaintube.ui.theme.SheetShape
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** Sheet content; the shell draws the scrim, card and handle around it. */
typealias SheetContent = @Composable ColumnScope.() -> Unit

/** Opens and closes the one sheet the shell can show. */
data class Sheets(val open: (SheetContent) -> Unit, val close: () -> Unit)

val LocalSheets = staticCompositionLocalOf { Sheets(open = {}, close = {}) }

private val Scrim = Color(0x6B1C140C)
private val HandleShape = RoundedCornerShape(3.dp)
private const val SHEET_MAX_HEIGHT = 0.84f

@Composable
fun SheetLayer(content: SheetContent?, onDismiss: () -> Unit) {
  val visible = remember { MutableTransitionState(false) }
  visible.targetState = content != null
  // Keeps drawing the last sheet while it slides away.
  val shown = remember { mutableStateOf(content) }
  if (content != null) shown.value = content
  Box(Modifier.fillMaxSize()) {
    AnimatedVisibility(visibleState = visible, enter = fadeIn(scrimFade()), exit = fadeOut(sheetOut())) {
      Box(
        Modifier.fillMaxSize()
          .background(Scrim)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          ),
      )
    }
    AnimatedVisibility(
      visibleState = visible,
      modifier = Modifier.align(Alignment.BottomCenter),
      enter = EnterTransition.None,
      exit = ExitTransition.None,
    ) {
      val progress by
        transition.animateFloat(
          transitionSpec = { if (targetState == EnterExitState.Visible) sheetIn() else sheetOut() },
          label = "sheet",
        ) {
          if (it == EnterExitState.Visible) 1f else 0f
        }
      val closing = transition.targetState != EnterExitState.Visible
      val colors = plainTubeColors
      Column(
        Modifier.fillMaxWidth()
          .graphicsLayer { sheetPose(1f - progress, closing) }
          .maxHeightFraction(SHEET_MAX_HEIGHT)
          .background(colors.surface, SheetShape)
          .verticalScroll(rememberScrollState())
          .windowInsetsPadding(WindowInsets.navigationBars)
          .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
      ) {
        Box(
          Modifier.align(Alignment.CenterHorizontally)
            .padding(bottom = 12.dp)
            .size(width = 40.dp, height = 5.dp)
            .background(colors.surface3, HandleShape),
        )
        shown.value?.invoke(this)
      }
    }
  }
}

private const val OPEN_TILT = 34f
private const val CLOSE_TILT = 20f
private const val OPEN_START_ALPHA = 0.4f
private val OpenDrop = 260.dp
private val CloseDrop = 300.dp
private val BottomEdge = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)

/** The card tips back and drops as it opens or closes; [k] is 1 when hidden and 0 at rest. */
private fun GraphicsLayerScope.sheetPose(k: Float, closing: Boolean) {
  rotationX = (if (closing) CLOSE_TILT else OPEN_TILT) * k
  translationY = (if (closing) CloseDrop else OpenDrop).toPx() * k
  alpha = if (closing) 1f - k else lerp(1f, OPEN_START_ALPHA, k)
  transformOrigin = BottomEdge
  cameraDistance = cameraDistanceFor(PerspectiveSheet)
}

private fun Modifier.maxHeightFraction(fraction: Float): Modifier = layout { measurable, constraints ->
  val placeable = measurable.measure(constraints.copy(maxHeight = (constraints.maxHeight * fraction).toInt()))
  layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
