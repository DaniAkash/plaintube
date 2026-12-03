package com.daniakash.plaintube.components.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.ui.motion.press
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS2

private val DropShape = RoundedCornerShape(24.dp)

/** What a drop zone says: its [art], a [title], a [hint] and what a tap does, for screen readers. */
data class FileDrop(val art: ImageVector, val title: String, val hint: String, val clickLabel: String)

/** The large card that opens the system file picker. While [reading] a picked file it cannot be tapped. */
@Composable
fun FileDropZone(drop: FileDrop, reading: Boolean, onChoose: () -> Unit) {
  val colors = plainTubeColors
  val source = remember { MutableInteractionSource() }
  val pressed by source.collectIsPressedAsState()
  val lift by animateFloatAsState(if (pressed) 1f else 0f, press(), label = "dropLift")
  Column(
    Modifier.padding(top = 18.dp)
      .fillMaxWidth()
      .graphicsLayer { translationY = -3.dp.toPx() * lift }
      .shadowS2(DropShape, colors)
      .background(colors.surface, DropShape)
      .border(2.dp, lerp(colors.line, colors.primary, lift), DropShape)
      .clickable(
        interactionSource = source,
        indication = null,
        enabled = !reading,
        role = Role.Button,
        onClickLabel = drop.clickLabel,
        onClick = onChoose,
      )
      .padding(horizontal = 16.dp, vertical = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Image(drop.art, contentDescription = null, modifier = Modifier.padding(bottom = 6.dp).size(72.dp, 64.dp))
    Text(
      if (reading) "Reading your file" else drop.title,
      style = displayStyle(weight = 700, size = 18f, lineHeight = 1.15f, tracking = 0.sp),
      color = colors.text,
    )
    Text(
      drop.hint,
      style = MaterialTheme.typography.bodyMedium,
      color = colors.muted,
      textAlign = TextAlign.Center,
    )
  }
}
