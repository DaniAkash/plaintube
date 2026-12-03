package com.daniakash.plaintube.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.SwitchRow
import com.daniakash.plaintube.modules.updates.UpdateProgress
import com.daniakash.plaintube.modules.updates.UpdateStatus
import com.daniakash.plaintube.ui.format.shortDate

private const val CHECK_FAILED = "Couldn't check for updates"

/** What the Update row says. A known update stays in it whatever the last check came to. */
fun updateLine(status: UpdateStatus): String {
  val offer = status.offer
  return when {
    status.progress == UpdateProgress.Checking -> "Checking"
    offer != null -> offer.update.versionName + if (offer.fits) " is out" else " needs a newer Android"
    status.progress == UpdateProgress.Failed -> CHECK_FAILED
    status.state.checkedAt != null || status.state.noRelease -> "Up to date"
    else -> "Not checked yet"
  }
}

/** Opens the update when there is one this phone can install, else checks for one. */
@Composable
fun UpdateRow(status: UpdateStatus, onShow: () -> Unit, onCheckNow: () -> Unit) {
  FactRow(
    "Update",
    updateLine(status),
    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    onClick = if (status.offer?.fits == true) onShow else onCheckNow,
  )
}

/** The switch for automatic checks, and a check by hand that works with it off too. */
@Composable
fun UpdateChecks(status: UpdateStatus, onAutoCheck: (Boolean) -> Unit, onCheckNow: () -> Unit) {
  SwitchRow(
    "Check for updates",
    checked = status.state.autoCheck,
    onCheckedChange = onAutoCheck,
    modifier = Modifier.padding(top = 8.dp),
    detail = "Once a day, while the app is open. Asks GitHub.",
  )
  Row(
    Modifier.fillMaxWidth().padding(top = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Key(
      "Check now",
      onClick = onCheckNow,
      size = KeySize.Small,
      enabled = status.progress != UpdateProgress.Checking,
    )
    val checkedAt = status.state.checkedAt
    when {
      status.progress == UpdateProgress.Failed && status.offer != null ->
        SettingsNote(CHECK_FAILED, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
      checkedAt != null -> SettingsNote("Last check ${shortDate(checkedAt)}", Modifier.weight(1f))
    }
  }
}
