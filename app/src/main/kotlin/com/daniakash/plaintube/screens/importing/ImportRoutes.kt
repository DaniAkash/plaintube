package com.daniakash.plaintube.screens.importing

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.daniakash.plaintube.app.ImportPick
import com.daniakash.plaintube.app.ImportPreview
import com.daniakash.plaintube.app.ImportUnpack
import com.daniakash.plaintube.app.Library
import com.daniakash.plaintube.app.NameFolders
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.modules.takeout.PickedFile
import com.daniakash.plaintube.modules.takeout.TakeoutReadError
import com.daniakash.plaintube.modules.takeout.TakeoutSummary
import com.daniakash.plaintube.modules.takeout.applyImport
import com.daniakash.plaintube.modules.takeout.draftOf
import com.daniakash.plaintube.modules.takeout.readPicked
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val UNREADABLE = "PlainTube couldn't read this file. Choose it again or download a new export."

@Composable
fun ImportGuideRoute(nav: Navigator) {
  ImportGuideScreen(onBack = nav.back, onHaveFile = { nav.go(ImportPick) })
}

/** The name of the file at [uri], as the user sees it. */
fun displayName(context: Context, uri: Uri): String =
  context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
    if (cursor.moveToFirst()) cursor.getString(0) else null
  } ?: uri.lastPathSegment.orEmpty()

private suspend fun readExport(context: Context, db: PlainTubeDatabase, uris: List<Uri>): TakeoutSummary =
  withContext(Dispatchers.IO) {
    val files = uris.map { uri ->
      PickedFile(displayName(context, uri)) {
        context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
      }
    }
    readPicked(files, knownShorts = db.videos().shortIds().toSet())
  }

@Composable
fun ImportPickRoute(nav: Navigator) {
  val graph = appGraph
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var error by rememberSaveable { mutableStateOf<String?>(null) }
  var reading by remember { mutableStateOf(false) }
  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      if (uris.isEmpty()) return@rememberLauncherForActivityResult
      reading = true
      error = null
      scope.launch {
        try {
          graph.importDraft.value = draftOf(readExport(context, graph.library, uris))
          nav.go(ImportUnpack)
        } catch (e: TakeoutReadError) {
          error = e.message
        } catch (_: IOException) {
          error = UNREADABLE
        } finally {
          reading = false
        }
      }
    }
  ImportPickScreen(error = error, reading = reading, onBack = nav.back, onChoose = { picker.launch(arrayOf("*/*")) })
}

@Composable
private fun MissingDraft(nav: Navigator) {
  OnboardingPage(footer = { Key("Choose the file again", onClick = { nav.setRoot(ImportPick) }) }) {
    PageTitle("Your export is no longer open")
  }
}

@Composable
fun ImportUnpackRoute(nav: Navigator) {
  val draft = appGraph.importDraft.value ?: return MissingDraft(nav)
  ImportUnpackScreen(draft.summary, onNext = { nav.replace(ImportPreview) })
}

@Composable
fun ImportPreviewRoute(nav: Navigator, now: () -> Long = System::currentTimeMillis) {
  val graph = appGraph
  val state = graph.importDraft
  val draft = state.value ?: return MissingDraft(nav)
  val scope = rememberCoroutineScope()
  var tab by rememberSaveable { mutableStateOf(PreviewTab.Creators) }
  var adding by remember { mutableStateOf(false) }
  val actions =
    PreviewActions(
      onBack = { nav.replace(ImportPick) },
      onTab = { tab = it },
      onToggle = { id ->
        state.value = draft.copy(picked = if (id in draft.picked) draft.picked - id else draft.picked + id)
      },
      onKeepHistory = { state.value = draft.copy(keepHistory = it) },
      onAdd = {
        adding = true
        scope.launch {
          val at = now()
          withContext(Dispatchers.IO) { graph.library.applyImport(draft, at) }
          val onboarded = graph.settings.appSettings().first().onboarded
          graph.settings.updateSettings { it.copy(lastImportAt = at) }
          nav.setRoot(if (onboarded) Library else NameFolders)
        }
      },
    )
  ImportPreviewScreen(draft, tab, now = remember { now() }, adding = adding, actions = actions)
}
