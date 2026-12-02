package com.daniakash.plaintube.components.feedback

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.motion.PerspectiveToast
import com.daniakash.plaintube.ui.motion.TOAST_HOLD_MS
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.motion.toastIn
import com.daniakash.plaintube.ui.theme.PillShape
import com.daniakash.plaintube.ui.theme.plainTubeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** A short message at the bottom of the screen; [undo] adds an Undo action. [id] restarts its timer. */
data class Snack(val message: String, val undo: (() -> Unit)?, val id: Long)

/** Shows snackbars from anywhere in the app. */
data class Snackbars(val show: (message: String, undo: (() -> Unit)?) -> Unit)

val LocalSnackbars = staticCompositionLocalOf { Snackbars(show = { _, _ -> }) }

private const val ENTER_TILT = -50f
private const val EXIT_MS = 180
private val EnterDrop = 22.dp

/** The one snackbar the shell can show, tipping up into place and leaving after a few seconds. */
@Composable
fun SnackbarLayer(snack: Snack?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
  val visible = remember { MutableTransitionState(false) }
  visible.targetState = snack != null
  val shown = remember { mutableStateOf(snack) }
  if (snack != null) shown.value = snack
  if (snack != null) {
    // A timer tied to the snack on screen: it leaves on its own unless a new one replaces it. The hold starts once the
    // pill is fully in, since right after another app (a file picker) the window can take seconds to draw again.
    LaunchedEffect(snack.id) {
      snapshotFlow { visible.isIdle && visible.currentState }.first { it }
      delay(TOAST_HOLD_MS)
      onDismiss()
    }
  }
  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
    AnimatedVisibility(visibleState = visible, enter = EnterTransition.None, exit = ExitTransition.None) {
      val p by
        transition.animateFloat(
          transitionSpec = { if (targetState == EnterExitState.Visible) toastIn() else tween(EXIT_MS) },
          label = "snack",
        ) {
          if (it == EnterExitState.Visible) 1f else 0f
        }
      shown.value?.let { current ->
        SnackPill(
          current,
          onDismiss,
          Modifier.graphicsLayer {
            translationY = EnterDrop.toPx() * (1f - p)
            rotationX = ENTER_TILT * (1f - p)
            alpha = p.coerceIn(0f, 1f)
            cameraDistance = cameraDistanceFor(PerspectiveToast)
          },
        )
      }
    }
  }
}

@Composable
private fun SnackPill(snack: Snack, onDismiss: () -> Unit, modifier: Modifier) {
  val colors = plainTubeColors
  Row(
    modifier
      .padding(horizontal = 16.dp)
      .shadow(elevation = 8.dp, shape = PillShape)
      .background(colors.toastBg, PillShape)
      .padding(horizontal = 16.dp, vertical = 11.dp)
      .semantics { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(snack.message, style = MaterialTheme.typography.labelMedium, color = colors.toastFg)
    val undo = snack.undo
    if (undo != null) {
      Text(
        "Undo",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = colors.toastLink,
        textDecoration = TextDecoration.Underline,
        modifier =
          Modifier.clickable(role = Role.Button) {
            undo()
            onDismiss()
          },
      )
    }
  }
}
