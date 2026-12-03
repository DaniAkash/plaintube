package com.daniakash.plaintube.screens.restore

import android.database.sqlite.SQLiteException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.daniakash.plaintube.app.Folders
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.RestorePreview
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.app.rememberFinishOnboarding
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.feedback.LocalSnackbars
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.modules.data.BackupProblem
import com.daniakash.plaintube.modules.data.RestorePlan
import com.daniakash.plaintube.modules.data.SameNames
import com.daniakash.plaintube.modules.data.applyRestore
import com.daniakash.plaintube.modules.data.previewRestore
import com.daniakash.plaintube.modules.data.readBackup
import com.daniakash.plaintube.modules.settings.appSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RestorePickRoute(nav: Navigator) {
  val graph = appGraph
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var problem by rememberSaveable { mutableStateOf<BackupProblem?>(null) }
  var reading by remember { mutableStateOf(false) }
  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      reading = true
      problem = null
      scope.launch {
        val result = withContext(Dispatchers.IO) { readBackup { context.contentResolver.openInputStream(uri) } }
        reading = false
        problem = result.problem
        if (result.opened != null) {
          graph.restoreDraft.value = result.opened
          nav.go(RestorePreview)
        }
      }
    }
  // A file that came through a chat or mail app may carry any type, so none is greyed out.
  RestorePickScreen(problem, reading, onBack = nav.back, onChoose = { picker.launch(arrayOf("*/*")) })
}

@Composable
private fun MissingBackup(nav: Navigator) {
  OnboardingPage(footer = { Key("Choose the file again", onClick = nav.back) }) {
    PageTitle("Your backup is no longer open")
  }
}

@Composable
fun RestorePreviewRoute(nav: Navigator, now: () -> Long = System::currentTimeMillis) {
  val graph = appGraph
  // Kept for as long as the page is, since a finished restore lets go of the draft before the page is gone.
  val opened = remember { graph.restoreDraft.value } ?: return MissingBackup(nav)
  val snackbars = LocalSnackbars.current
  val scope = rememberCoroutineScope()
  val finishOnboarding = rememberFinishOnboarding(nav)
  var tab by rememberSaveable { mutableStateOf(RestoreTab.Folders) }
  var sameNames by rememberSaveable { mutableStateOf(SameNames.Combine) }
  var restoring by remember { mutableStateOf(false) }
  val plans by
    produceState<Map<SameNames, RestorePlan>?>(null, graph.library, opened) {
      value =
        withContext(Dispatchers.IO) {
          SameNames.entries.associateWith { graph.library.previewRestore(opened.backup, it) }
        }
    }
  fun restore() {
    restoring = true
    scope.launch {
      val added =
        try {
          withContext(Dispatchers.IO) { graph.library.applyRestore(opened.backup, sameNames, now()) }
        } catch (_: SQLiteException) {
          // The transaction took everything back, so the same restore can be tried again.
          restoring = false
          snackbars.show("Couldn't restore the backup. Nothing was changed.", null)
          return@launch
        }
      graph.restoreDraft.value = null
      if (graph.settings.appSettings().first().onboarded) {
        nav.setRoot(Folders)
        graph.feeds.refreshIfStale()
      } else {
        finishOnboarding()
      }
      snackbars.show(restoredLine(added), null)
    }
  }
  // Leaving halfway would cancel the restore without a word.
  BackHandler(enabled = restoring) {}
  RestorePreviewScreen(
    RestoreView(opened, plans?.get(sameNames), sameNames, tab, restoring),
    RestoreActions(
      onBack = { if (!restoring) nav.back() },
      onTab = { tab = it },
      onSameNames = { if (!restoring) sameNames = it },
      onRestore = ::restore,
    ),
  )
}
