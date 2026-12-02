package com.daniakash.plaintube.components.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.ui.theme.PillShape
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val DotShape = RoundedCornerShape(4.dp)

/** A filter chip; the selected one inverts to the ink colour. A [dot] shows a folder colour, [count] a small number. */
@Composable
fun PlainChip(
  text: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  dot: Color? = null,
  icon: ImageVector? = null,
  count: Int? = null,
) {
  val colors = plainTubeColors
  val source = remember { MutableInteractionSource() }
  val surface =
    if (selected) {
      Modifier.shadowS1(PillShape, colors).background(colors.chipOnBg, PillShape)
    } else {
      Modifier.shadowS1(PillShape, colors)
        .background(colors.surface, PillShape)
        .border(width = 1.dp, color = colors.line, shape = PillShape)
    }
  val ink = if (selected) colors.chipOnFg else colors.text
  Row(
    modifier =
      modifier
        .scaledBy(pressScaleOf(PRESS_CHIP, source))
        .then(surface)
        .clip(PillShape)
        .selectable(
          selected = selected,
          interactionSource = source,
          indication = ripple(),
          role = Role.Tab,
          onClick = onClick,
        )
        .defaultMinSize(minHeight = 36.dp)
        .padding(horizontal = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(7.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (dot != null) Box(Modifier.size(10.dp).background(dot, DotShape))
    if (icon != null) Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
    Text(
      text,
      color = ink,
      style = MaterialTheme.typography.labelMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    if (count != null) {
      Text(
        count.toString(),
        color = colors.primaryInk,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
        modifier = Modifier.background(colors.primary, PillShape).padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }
  }
}
