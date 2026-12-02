package com.daniakash.plaintube.screens.consent

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.legal.LegalLinks
import com.daniakash.plaintube.components.onboarding.Kicker
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.components.onboarding.Step
import com.daniakash.plaintube.components.onboarding.Steps
import com.daniakash.plaintube.modules.legal.LegalDoc
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val ConsentSteps =
  listOf(
    Step(
      "What stays on this phone",
      "Your Takeout file, folders, playlists and watch history. There is no PlainTube server and no account.",
    ),
    Step(
      "What YouTube sees",
      "Videos play in YouTube's own player. It loads from YouTube, may keep data in the player and serves ads, " +
        "under the Google Privacy Policy. PlainTube keeps cookies off in it.",
    ),
    Step("Delete any time", "Settings has Delete all PlainTube data. It does not touch anything stored by YouTube."),
  )

/** First-run consent: the privacy policy and YouTube's Terms, agreed before anything else. */
@Composable
fun ConsentScreen(
  onBack: (() -> Unit)?,
  onOpenLegal: (LegalDoc) -> Unit,
  onAgree: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OnboardingPage(
    modifier = modifier,
    onBack = onBack,
    footer = { Key("Agree and continue", onClick = onAgree, style = KeyStyle.Primary, size = KeySize.Wide) },
  ) {
    Kicker("Before you start")
    PageTitle("PlainTube plays videos with YouTube")
    PageSub(
      "PlainTube uses YouTube API Services. By using PlainTube you agree to be bound by the YouTube Terms of Service.",
    )
    Steps(ConsentSteps)
    LegalLinks(onOpen = onOpenLegal, modifier = Modifier.padding(top = 8.dp))
    Text(
      "PlainTube works with YouTube. It is not made, endorsed or sponsored by YouTube.",
      style = MaterialTheme.typography.bodySmall,
      color = plainTubeColors.faint,
      modifier = Modifier.padding(top = 6.dp),
    )
  }
}
