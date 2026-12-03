package com.daniakash.plaintube.screens.welcome

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.components.scenes.HeroScene

/** The first screen: what PlainTube is, and the two ways in. */
@Composable
fun WelcomeScreen(onImport: () -> Unit, onRestore: () -> Unit, modifier: Modifier = Modifier) {
  OnboardingPage(
    modifier = modifier,
    scrollable = false,
    footer = {
      Key("Get started", onClick = onImport, style = KeyStyle.Primary, size = KeySize.Wide)
      Key("Restore a backup", onClick = onRestore, style = KeyStyle.Ghost, size = KeySize.Wide)
    },
  ) {
    HeroScene(Modifier.weight(1f).fillMaxWidth().heightIn(min = 120.dp))
    PageTitle("Only the channels you follow.", size = 34.sp)
    PageSub("Import your subscriptions from Google Takeout and sort them into folders.", size = 15.5.sp)
  }
}
