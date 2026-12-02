package com.daniakash.plaintube.screens.importing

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.onboarding.ErrorNote
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.ui.icons.ZipArt
import com.daniakash.plaintube.ui.motion.press
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS2

private val DropShape = RoundedCornerShape(24.dp)

/** Where the user hands PlainTube their export, through the system file picker. */
@Composable
fun ImportPickScreen(
  error: String?,
  reading: Boolean,
  onBack: () -> Unit,
  onChoose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OnboardingPage(modifier = modifier, onBack = onBack) {
    PageTitle("Choose your Takeout file")
    PageSub("It stays on this phone. Nothing gets uploaded, and there is no account to create.")
    DropZone(reading, onChoose)
    if (error != null) ErrorNote(error)
  }
}

@Composable
private fun DropZone(reading: Boolean, onChoose: () -> Unit) {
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
        onClickLabel = "Choose your Takeout file",
        onClick = onChoose,
      )
      .padding(horizontal = 16.dp, vertical = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Image(ZipArt, contentDescription = null, modifier = Modifier.padding(bottom = 6.dp).size(72.dp, 64.dp))
    Text(
      if (reading) "Reading your file" else "Choose takeout.zip",
      style = displayStyle(weight = 700, size = 18f, lineHeight = 1.15f, tracking = 0.sp),
      color = colors.text,
    )
    Text(
      "You can also pick a .csv, .json or .html file from inside it.",
      style = MaterialTheme.typography.bodyMedium,
      color = colors.muted,
      textAlign = TextAlign.Center,
    )
  }
}
