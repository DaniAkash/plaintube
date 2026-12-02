package com.daniakash.plaintube.components.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.ui.theme.PillShape
import com.daniakash.plaintube.ui.theme.PlainTubeColors
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.primaryGlow
import com.daniakash.plaintube.ui.theme.shadowS1

/** The prototype's pill buttons ("keys"). */
enum class KeyStyle {
  Default,
  Primary,
  Ghost,
}

/** How big a key is: small chips of action, regular, or a full-width call to action. */
enum class KeySize(val minHeight: Dp, val horizontalPadding: Dp, val fontSize: Float) {
  Small(minHeight = 36.dp, horizontalPadding = 13.dp, fontSize = 13f),
  Regular(minHeight = 44.dp, horizontalPadding = 16.dp, fontSize = 15f),
  Wide(minHeight = 52.dp, horizontalPadding = 16.dp, fontSize = 16f),
}

private const val DISABLED_ALPHA = 0.45f

private fun Modifier.keySurface(style: KeyStyle, colors: PlainTubeColors): Modifier =
  when (style) {
    KeyStyle.Primary ->
      primaryGlow(PillShape, colors)
        .background(Brush.verticalGradient(listOf(colors.primary2, colors.primary)), PillShape)
    KeyStyle.Ghost -> border(width = 1.5.dp, color = colors.line2, shape = PillShape)
    KeyStyle.Default ->
      shadowS1(PillShape, colors)
        .background(colors.surface, PillShape)
        .border(width = 1.dp, color = colors.line, shape = PillShape)
  }

@Composable
fun Key(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  style: KeyStyle = KeyStyle.Default,
  size: KeySize = KeySize.Regular,
  icon: ImageVector? = null,
  enabled: Boolean = true,
) {
  KeyLayout(onClick, modifier, style, size, enabled) {
    val colors = plainTubeColors
    val ink = if (style == KeyStyle.Primary) colors.primaryInk else colors.text
    if (icon != null) Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
    Text(
      text,
      color = ink,
      style = MaterialTheme.typography.labelLarge.copy(fontSize = size.fontSize.sp),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun KeyLayout(
  onClick: () -> Unit,
  modifier: Modifier,
  style: KeyStyle,
  size: KeySize,
  enabled: Boolean,
  content: @Composable RowScope.() -> Unit,
) {
  val colors = plainTubeColors
  val source = remember { MutableInteractionSource() }
  val width = if (size == KeySize.Wide) Modifier.fillMaxWidth() else Modifier
  Row(
    modifier =
      modifier
        .then(width)
        .alpha(if (enabled) 1f else DISABLED_ALPHA)
        .scaledBy(pressScaleOf(PRESS_KEY, source))
        .keySurface(style, colors)
        .clip(PillShape)
        .clickable(
          interactionSource = source,
          indication = ripple(),
          enabled = enabled,
          role = Role.Button,
          onClick = onClick,
        )
        .defaultMinSize(minHeight = size.minHeight)
        .padding(horizontal = size.horizontalPadding),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
  )
}
