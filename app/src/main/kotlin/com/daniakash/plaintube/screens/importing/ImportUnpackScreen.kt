package com.daniakash.plaintube.screens.importing

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.modules.takeout.TakeoutFile
import com.daniakash.plaintube.modules.takeout.TakeoutKind
import com.daniakash.plaintube.modules.takeout.TakeoutSummary
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.icons.ZipArt
import com.daniakash.plaintube.ui.theme.MonoStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** What a recognised file held, in words. */
fun rowsLabel(file: TakeoutFile): String =
  when (file.kind) {
    TakeoutKind.Subscriptions -> plural(file.rows, "channel")
    TakeoutKind.PlaylistIndex -> plural(file.rows, "playlist")
    TakeoutKind.PlaylistVideos -> plural(file.rows, "video")
    TakeoutKind.History -> plural(file.rows, "entry", "entries")
    TakeoutKind.Other,
    TakeoutKind.Unreadable -> ""
  }

/** The files found in the export, one line each; the animated unpacking takes this screen's place later. */
@Composable
fun ImportUnpackScreen(summary: TakeoutSummary, onNext: () -> Unit, modifier: Modifier = Modifier) {
  OnboardingPage(
    modifier = modifier,
    footer = { Key("See what we found", onClick = onNext, style = KeyStyle.Primary, size = KeySize.Wide) },
  ) {
    Box(Modifier.fillMaxWidth().heightIn(min = 220.dp), contentAlignment = Alignment.Center) {
      Image(ZipArt, contentDescription = null, modifier = Modifier.size(144.dp, 128.dp))
    }
    PageTitle(plural(summary.creators.size, "creator") + " found")
    Column(
      Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      summary.files.forEach { FileLine(it) }
    }
  }
}

@Composable
private fun FileLine(file: TakeoutFile) {
  val colors = plainTubeColors
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      file.path.substringAfterLast('/'),
      style = MonoStyle.copy(fontWeight = FontWeight.Medium),
      color = colors.onSoft,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    Text(rowsLabel(file), style = MonoStyle, color = colors.muted)
  }
}
