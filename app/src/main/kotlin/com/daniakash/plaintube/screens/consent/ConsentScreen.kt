package com.daniakash.plaintube.screens.consent

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.legal.LegalLinks
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.components.onboarding.Step
import com.daniakash.plaintube.components.onboarding.Steps
import com.daniakash.plaintube.modules.legal.LegalDoc

private val ConsentSteps =
  listOf(
    Step(
      "On this phone",
      "Your folders, playlists and watch history stay here. PlainTube has no account or server.",
    ),
    Step(
      "In the player",
      "Videos play in YouTube's player, which may show ads and store data under the Google Privacy Policy. " +
        "PlainTube turns its cookies off.",
    ),
    Step("Delete any time", "Use Delete all PlainTube data in About and settings."),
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
    PageTitle("Before you start")
    PageSub(
      "PlainTube uses YouTube API Services. By using PlainTube, you agree to be bound by the YouTube Terms of Service.",
    )
    Steps(ConsentSteps)
    LegalLinks(onOpen = onOpenLegal, modifier = Modifier.padding(top = 8.dp))
  }
}
