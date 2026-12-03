package com.daniakash.plaintube.components.updates

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.sheets.Sheets
import com.daniakash.plaintube.modules.handoff.openInBrowser
import com.daniakash.plaintube.modules.updates.InstalledApp
import com.daniakash.plaintube.modules.updates.UpdateChecker
import com.daniakash.plaintube.modules.updates.UpdateManifest
import com.daniakash.plaintube.modules.updates.releasePage
import com.daniakash.plaintube.ui.format.fileSize
import com.daniakash.plaintube.ui.format.longDate
import com.daniakash.plaintube.ui.theme.plainTubeColors
import java.time.LocalDate

/** Opens the sheet about [update], whose download page opens in the browser. */
fun Sheets.showUpdate(update: UpdateManifest, installed: InstalledApp, updates: UpdateChecker, context: Context) {
  fun closing(action: () -> Unit): () -> Unit = {
    close()
    action()
  }
  open {
    UpdateSheet(
      update,
      installed,
      onOpenPage = closing { openInBrowser(context, releasePage(update)) },
      onLater = closing(updates.later),
      onSkip = closing(updates.skip),
    )
  }
}

/** What is new in [update], and what to do about it. An important one cannot be skipped. */
@Composable
fun ColumnScope.UpdateSheet(
  update: UpdateManifest,
  installed: InstalledApp,
  onOpenPage: () -> Unit,
  onLater: () -> Unit,
  onSkip: () -> Unit,
) {
  val colors = plainTubeColors
  Text(
    "PlainTube ${update.versionName}",
    style = MaterialTheme.typography.titleLarge,
    color = colors.text,
    modifier = Modifier.semantics { heading() },
  )
  if (update.notes.isNotEmpty()) Notes(update.notes)
  val facts = "${fileSize(update.apk.size)} · ${longDate(LocalDate.parse(update.published))}"
  Text(
    "$facts. You have ${installed.versionName}.",
    style = MaterialTheme.typography.bodySmall,
    color = colors.muted,
    modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
  )
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Key("Open the download page", onClick = onOpenPage, style = KeyStyle.Primary, size = KeySize.Wide)
    Key(
      if (update.important) "Remind me tomorrow" else "Remind me in a week",
      onClick = onLater,
      size = KeySize.Wide,
    )
    if (!update.important) Key("Skip this version", onClick = onSkip, size = KeySize.Wide)
  }
  Text(
    "Opens in your browser. Android asks before installing. Your library stays.",
    style = MaterialTheme.typography.bodySmall,
    color = colors.muted,
    modifier = Modifier.padding(top = 14.dp),
  )
}

@Composable
private fun Notes(notes: List<String>) {
  val colors = plainTubeColors
  Text(
    "What's new",
    style = MaterialTheme.typography.titleSmall,
    color = colors.text,
    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp).semantics { heading() },
  )
  notes.forEach { note ->
    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        "•",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.muted,
        modifier = Modifier.clearAndSetSemantics {},
      )
      Text(note, style = MaterialTheme.typography.bodyMedium, color = colors.text)
    }
  }
}
