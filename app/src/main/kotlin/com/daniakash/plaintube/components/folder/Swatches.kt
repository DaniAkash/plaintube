package com.daniakash.plaintube.components.folder

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.motion.press
import com.daniakash.plaintube.ui.theme.FolderColor
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val SwatchShape = RoundedCornerShape(12.dp)
private val RingShape = RoundedCornerShape(16.dp)
private val SwatchRim = Color(0x66FFFFFF)
private const val LIFT_SCALE = 0.05f

/** The seven folder colours as a radio group; the chosen one lifts and gets a ring. */
@Composable
fun Swatches(selected: FolderColor, onSelect: (FolderColor) -> Unit, modifier: Modifier = Modifier) {
  FlowRow(
    modifier.padding(top = 12.dp).selectableGroup().semantics { contentDescription = "Folder colour" },
    horizontalArrangement = Arrangement.spacedBy(9.dp),
    verticalArrangement = Arrangement.spacedBy(9.dp),
  ) {
    FolderColor.entries.forEach { color -> Swatch(color, color == selected) { onSelect(color) } }
  }
}

@Composable
private fun Swatch(color: FolderColor, selected: Boolean, onClick: () -> Unit) {
  val colors = plainTubeColors
  val k by animateFloatAsState(if (selected) 1f else 0f, press(), label = "swatch")
  Box(
    Modifier.size(44.dp)
      .graphicsLayer {
        translationY = -3.dp.toPx() * k
        scaleX = 1f + LIFT_SCALE * k
        scaleY = 1f + LIFT_SCALE * k
      }
      .border(2.5.dp, colors.text.copy(alpha = k), RingShape)
      .padding(4.dp)
      .shadow(elevation = 3.dp, shape = SwatchShape)
      .background(colors.folders.getValue(color), SwatchShape)
      .border(2.dp, SwatchRim, SwatchShape)
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .semantics { contentDescription = color.label },
  )
}
