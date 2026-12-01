package com.daniakash.plaintube.components.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.components.legal.linkedString
import com.daniakash.plaintube.ui.icons.LucideChevronLeft
import com.daniakash.plaintube.ui.theme.HeroTitleStyle
import com.daniakash.plaintube.ui.theme.PillShape
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private const val FOOTER_FADE = 0.18f
private val StepShape = RoundedCornerShape(18.dp)

/**
 * The full-bleed page every onboarding step uses: optional back button, content that scrolls, and a footer that stays
 * put with the content fading under it.
 */
@Composable
fun OnboardingPage(
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
  scrollable: Boolean = true,
  footer: (@Composable ColumnScope.() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = plainTubeColors
  Column(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
    val scroll = if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier
    Column(Modifier.weight(1f).fillMaxWidth().then(scroll).padding(horizontal = 20.dp).padding(top = 12.dp)) {
      if (onBack != null) {
        PlainIconButton(LucideChevronLeft, "Back", onBack)
        Spacer(Modifier.height(12.dp))
      }
      content()
      Spacer(Modifier.height(12.dp))
    }
    if (footer != null) {
      Column(
        Modifier.fillMaxWidth()
          .background(Brush.verticalGradient(0f to Color.Transparent, FOOTER_FADE to colors.bg))
          .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = footer,
      )
    }
  }
}

/** The small pill above an onboarding title. */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  Text(
    text,
    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
    color = colors.onSoft,
    modifier = modifier.padding(bottom = 12.dp).background(colors.primarySoft, PillShape).padding(10.dp, 6.dp),
  )
}

/** An onboarding title; the welcome uses the full 34 sp, later steps a little less. */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier, size: TextUnit = 29.sp) {
  Text(
    text,
    style = HeroTitleStyle.copy(fontSize = size, lineHeight = size * 1.03f),
    color = plainTubeColors.text,
    modifier = modifier.semantics { heading() },
  )
}

/** The muted line under an onboarding title. */
@Composable
fun PageSub(text: String, modifier: Modifier = Modifier, size: TextUnit = 14.5.sp) {
  Text(
    text,
    style = MaterialTheme.typography.bodyLarge.copy(fontSize = size),
    color = plainTubeColors.muted,
    modifier = modifier.padding(top = 10.dp),
  )
}

/** A numbered step: a bold line and a muted explanation that may hold `[text](url)` links. */
data class Step(val title: String, val body: String)

@Composable
fun Steps(steps: List<Step>, modifier: Modifier = Modifier) {
  Column(modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    steps.forEachIndexed { i, step -> StepCard(i + 1, step) }
  }
}

@Composable
private fun StepCard(number: Int, step: Step) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth().shadowS1(StepShape, colors).background(colors.surface, StepShape).padding(13.dp),
    horizontalArrangement = Arrangement.spacedBy(11.dp),
  ) {
    Box(Modifier.size(28.dp).background(colors.primarySoft, CircleShape), contentAlignment = Alignment.Center) {
      Text(
        "$number",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = colors.onSoft,
      )
    }
    Column(Modifier.weight(1f)) {
      Text(step.title, style = MaterialTheme.typography.labelLarge, color = colors.text)
      Text(
        linkedString(step.body, colors.primary),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.muted,
        modifier = Modifier.padding(top = 2.dp),
      )
    }
  }
}

private val ErrorShape = RoundedCornerShape(14.dp)

/** A warm warning box, read out as an alert. */
@Composable
fun ErrorNote(text: String, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = colors.errFg,
    modifier =
      modifier
        .padding(top = 14.dp)
        .fillMaxWidth()
        .background(colors.errBg, ErrorShape)
        .border(1.dp, colors.errLine, ErrorShape)
        .padding(horizontal = 12.dp, vertical = 11.dp)
        .semantics { liveRegion = LiveRegionMode.Assertive },
  )
}

/** A small muted note. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
  Text(
    text,
    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
    color = plainTubeColors.muted,
    modifier = modifier,
  )
}
