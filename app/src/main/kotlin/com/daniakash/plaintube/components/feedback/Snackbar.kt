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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.motion.OFFER_HOLD_MS
import com.daniakash.plaintube.ui.motion.PerspectiveToast
import com.daniakash.plaintube.ui.motion.TOAST_HOLD_MS
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.motion.toastIn
import com.daniakash.plaintube.ui.theme.plainTubeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** Something a snackbar offers to do. */
data class SnackAction(val label: String, val onClick: () -> Unit)

/** A short message at the bottom of the screen for [holdMs], with up to two [actions]. [id] restarts its timer. */
data class Snack(
  val message: String,
  val actions: List<SnackAction>,
  val id: Long,
  val holdMs: Long = TOAST_HOLD_MS,
)

/**
 * Shows snackbars from anywhere in the app: [show] with an optional Undo, [offer] with any actions and more time to
 * choose one.
 */
data class Snackbars(
  val show: (message: String, undo: (() -> Unit)?) -> Unit,
  val offer: (message: String, actions: List<SnackAction>) -> Unit,
)

/** How snackbars reach the shell, which shows one at a time. */
fun snackbarsInto(show: (Snack) -> Unit) =
  Snackbars(
    show = { message, undo ->
      show(Snack(message, listOfNotNull(undo?.let { SnackAction("Undo", it) }), System.nanoTime()))
    },
    offer = { message, actions -> show(Snack(message, actions, System.nanoTime(), OFFER_HOLD_MS)) },
  )

val LocalSnackbars = staticCompositionLocalOf { snackbarsInto {} }

private val SnackShape = RoundedCornerShape(24.dp)
private val ActionShape = RoundedCornerShape(10.dp)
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
  val accessibility = LocalAccessibilityManager.current
  if (snack != null) {
    // A timer tied to the snack on screen: it leaves on its own unless a new one replaces it. The hold starts once the
    // pill is fully in, since right after another app (a file picker) the window can take seconds to draw again.
    LaunchedEffect(snack.id) {
      snapshotFlow { visible.isIdle && visible.currentState }.first { it }
      val hold =
        accessibility
          ?.takeIf { snack.actions.isNotEmpty() }
          ?.calculateRecommendedTimeoutMillis(snack.holdMs, containsControls = true)
      delay(hold ?: snack.holdMs)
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
      .shadow(elevation = 8.dp, shape = SnackShape)
      .background(colors.toastBg, SnackShape)
      .defaultMinSize(minHeight = 44.dp)
      .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
      .semantics { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      snack.message,
      style = MaterialTheme.typography.labelMedium,
      color = colors.toastFg,
      modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
    )
    snack.actions.forEach { action ->
      Text(
        action.label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = colors.toastLink,
        textDecoration = TextDecoration.Underline,
        maxLines = 1,
        modifier =
          Modifier.clip(ActionShape)
            .clickable(role = Role.Button) {
              onDismiss()
              action.onClick()
            }
            .padding(8.dp),
      )
    }
  }
}
