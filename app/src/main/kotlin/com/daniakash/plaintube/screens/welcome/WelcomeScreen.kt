package com.daniakash.plaintube.screens.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.folder.FolderCard
import com.daniakash.plaintube.components.onboarding.Kicker
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.ui.icons.LucideCheck
import com.daniakash.plaintube.ui.theme.FolderColor
import com.daniakash.plaintube.ui.theme.PillShape
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val Promises = listOf("No account", "No tracking", "No Shorts")

/** The first screen: what PlainTube is, and the way in. */
@Composable
fun WelcomeScreen(onImport: () -> Unit, modifier: Modifier = Modifier) {
  OnboardingPage(
    modifier = modifier,
    scrollable = false,
    footer = { Key("Import my subscriptions", onClick = onImport, style = KeyStyle.Primary, size = KeySize.Wide) },
  ) {
    Box(Modifier.weight(1f).fillMaxWidth().heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
      FolderCard(
        name = "Curiosity",
        color = plainTubeColors.folders.getValue(FolderColor.Sunflower),
        modifier = Modifier.width(150.dp),
      )
    }
    Kicker("Open source. On F-Droid.")
    PageTitle("The creators you chose, and nothing else.", size = 34.sp)
    PageSub(
      "Bring your subscriptions over from Google Takeout, sort them into folders, and watch without a feed " +
        "deciding what comes next.",
      size = 15.5.sp,
    )
    TrustRow()
  }
}

@Composable
private fun TrustRow() {
  val colors = plainTubeColors
  FlowRow(
    Modifier.padding(top = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Promises.forEach { promise ->
      Row(
        Modifier.shadowS1(PillShape, colors).background(colors.surface, PillShape).padding(10.dp, 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(LucideCheck, contentDescription = null, tint = colors.primary, modifier = Modifier.size(14.dp))
        Text(promise, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = colors.muted)
      }
    }
  }
}
