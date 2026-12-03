package com.daniakash.plaintube.screens.restore

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.daniakash.plaintube.components.onboarding.ErrorNote
import com.daniakash.plaintube.components.onboarding.FileDrop
import com.daniakash.plaintube.components.onboarding.FileDropZone
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.modules.data.BackupProblem
import com.daniakash.plaintube.ui.icons.ZipArt

private val BackupDrop =
  FileDrop(
    ZipArt,
    title = "Choose backup file",
    hint = "Its name starts with plaintube.",
    clickLabel = "Choose your backup",
  )

private fun problemText(problem: BackupProblem): String =
  when (problem) {
    BackupProblem.NotABackup -> "This isn't a PlainTube backup, or the file is damaged."
    BackupProblem.NewerApp -> "This backup was made by a newer PlainTube. Update the app, then try again."
    BackupProblem.TooLarge -> "This file is too large to be a PlainTube backup."
    BackupProblem.Unreadable -> "PlainTube couldn't read this file. Choose it again."
  }

/** Where the user hands PlainTube a backup, through the system file picker. */
@Composable
fun RestorePickScreen(
  problem: BackupProblem?,
  reading: Boolean,
  onBack: () -> Unit,
  onChoose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OnboardingPage(modifier = modifier, onBack = onBack) {
    PageTitle("Choose your backup")
    PageSub("PlainTube reads it on this phone. Nothing is uploaded.")
    FileDropZone(BackupDrop, reading, onChoose)
    if (problem != null) ErrorNote(problemText(problem))
  }
}
