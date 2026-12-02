package com.daniakash.plaintube.screens.importing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.onboarding.Note
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.components.onboarding.Step
import com.daniakash.plaintube.components.onboarding.Steps
import com.daniakash.plaintube.ui.theme.MonoStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val GuideSteps =
  listOf(
    Step(
      "Open Google Takeout",
      "Go to [takeout.google.com](https://takeout.google.com) on the account you watch with.",
    ),
    Step("Pick only YouTube", "Choose Deselect all, then tick YouTube and YouTube Music."),
    Step(
      "Leave your uploads out",
      "Under All YouTube data included, keep history, playlists and subscriptions. Untick videos, or the file can " +
        "get huge.",
    ),
    Step("Export once, as a .zip", "Google emails you a download link. Save the file to this phone."),
  )

private val TreeLines =
  listOf(
    "  subscriptions/subscriptions.csv",
    "  playlists/playlists.csv",
    "  playlists/<name>-videos.csv",
    "  history/watch-history.html  or .json",
  )

private val TreeShape = RoundedCornerShape(16.dp)

/** How to ask Google Takeout for the right export. */
@Composable
fun ImportGuideScreen(onBack: () -> Unit, onHaveFile: () -> Unit, modifier: Modifier = Modifier) {
  OnboardingPage(
    modifier = modifier,
    onBack = onBack,
    footer = { Key("I have my file", onClick = onHaveFile, style = KeyStyle.Primary, size = KeySize.Wide) },
  ) {
    PageTitle("First, ask Google for your data")
    PageSub(
      "It takes a minute to request. Google emails you a link when the file is ready, which can take a few minutes " +
        "or a few days.",
    )
    Steps(GuideSteps)
    ExportTree()
    Note(
      "File names change with your Google language. We read what is inside them, so that is fine.",
      Modifier.padding(top = 10.dp),
    )
  }
}

@Composable
private fun ExportTree() {
  val colors = plainTubeColors
  val tree = buildAnnotatedString {
    withStyle(SpanStyle(color = colors.onSoft, fontWeight = FontWeight.Medium)) {
      append("Takeout/YouTube and YouTube Music/")
    }
    TreeLines.forEach { append("\n$it") }
  }
  Text(
    tree,
    style = MonoStyle,
    color = colors.muted,
    softWrap = false,
    modifier =
      Modifier.padding(top = 12.dp)
        .fillMaxWidth()
        .background(colors.bg2, TreeShape)
        .border(1.dp, colors.line, TreeShape)
        .horizontalScroll(rememberScrollState())
        .padding(12.dp)
        .semantics { contentDescription = "What is inside the export" },
  )
}
