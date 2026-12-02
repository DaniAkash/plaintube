package com.daniakash.plaintube.components.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val IconButtonShape = RoundedCornerShape(14.dp)

/** How far a disabled icon button fades: the watch view's prev and next in the prototype. */
private const val ICON_DISABLED_ALPHA = 0.35f

/** A 40 dp square icon button; [bare] drops the card background, as in the top bar. Disabled, it fades. */
@Composable
fun PlainIconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  bare: Boolean = false,
  enabled: Boolean = true,
  disabledAlpha: Float = ICON_DISABLED_ALPHA,
) {
  val colors = plainTubeColors
  val source = remember { MutableInteractionSource() }
  val card =
    if (bare) Modifier else Modifier.shadowS1(IconButtonShape, colors).background(colors.surface, IconButtonShape)
  Box(
    modifier =
      modifier
        .size(40.dp)
        .scaledBy(pressScaleOf(PRESS_ICON, source))
        .alpha(if (enabled) 1f else disabledAlpha)
        .then(card)
        .clip(IconButtonShape)
        .clickable(
          interactionSource = source,
          indication = ripple(),
          enabled = enabled,
          role = Role.Button,
          onClickLabel = null,
          onClick = onClick,
        )
        .semantics { this.contentDescription = contentDescription },
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = colors.text)
  }
}
