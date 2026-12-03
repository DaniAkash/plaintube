package com.daniakash.plaintube.screens.importing

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.daniakash.plaintube.components.onboarding.ErrorNote
import com.daniakash.plaintube.components.onboarding.FileDrop
import com.daniakash.plaintube.components.onboarding.FileDropZone
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.ui.icons.ZipArt

private val TakeoutDrop =
  FileDrop(
    ZipArt,
    title = "Choose takeout.zip",
    hint = "You can also pick a .csv, .json or .html file from inside it.",
    clickLabel = "Choose your Takeout file",
  )

/** Where the user hands PlainTube their export, through the system file picker. */
@Composable
fun ImportPickScreen(
  error: String?,
  reading: Boolean,
  onBack: () -> Unit,
  onChoose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OnboardingPage(modifier = modifier, onBack = onBack) {
    PageTitle("Choose your Takeout file")
    PageSub("PlainTube reads it on this phone. Nothing is uploaded.")
    FileDropZone(TakeoutDrop, reading, onChoose)
    if (error != null) ErrorNote(error)
  }
}
