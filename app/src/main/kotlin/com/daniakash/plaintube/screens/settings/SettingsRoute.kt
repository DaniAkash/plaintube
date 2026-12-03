package com.daniakash.plaintube.screens.settings

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.ImportPick
import com.daniakash.plaintube.app.LocalStopPlayback
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.Welcome
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.feedback.LocalSnackbars
import com.daniakash.plaintube.components.feedback.Snackbars
import com.daniakash.plaintube.components.legal.LegalSheet
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.components.sheets.Sheets
import com.daniakash.plaintube.components.updates.showUpdate
import com.daniakash.plaintube.modules.data.BackupProblem
import com.daniakash.plaintube.modules.data.RestorePlan
import com.daniakash.plaintube.modules.data.SameNames
import com.daniakash.plaintube.modules.data.applyRestore
import com.daniakash.plaintube.modules.data.backupFileName
import com.daniakash.plaintube.modules.data.deleteAllData
import com.daniakash.plaintube.modules.data.encodeBackup
import com.daniakash.plaintube.modules.data.exportBackup
import com.daniakash.plaintube.modules.data.readBackup
import com.daniakash.plaintube.modules.pip.canOfferPip
import com.daniakash.plaintube.modules.settings.AppSettings
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.screens.home.forgetHomeTabs
import com.daniakash.plaintube.screens.importing.displayName
import com.daniakash.plaintube.ui.format.plural
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The installed version name, or empty when the system does not say. */
fun versionName(context: Context): String =
  try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
  } catch (_: PackageManager.NameNotFoundException) {
    ""
  }

private const val JSON = "application/json"

@Composable
fun SettingsRoute(nav: Navigator) {
  val graph = appGraph
  val store = graph.settings
  val context = LocalContext.current
  val sheets = LocalSheets.current
  val snackbars = LocalSnackbars.current
  val stopPlayback = LocalStopPlayback.current
  val scope = rememberCoroutineScope()
  val settings by remember(store) { store.appSettings() }.collectAsStateWithLifecycle(null)
  val exporter =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON)) { uri ->
      uri?.let { scope.exportTo(context, graph, it, snackbars) }
    }
  val importer =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri?.let { scope.importFrom(context, graph, it, snackbars) }
    }
  val activity = LocalActivity.current
  val pipOffered = remember(activity) { activity != null && canOfferPip(activity) }
  val status by graph.updates.status.collectAsStateWithLifecycle()
  val current = settings ?: return
  val updates = status ?: return
  fun update(change: (AppSettings) -> AppSettings) {
    scope.launch { store.updateSettings(change) }
  }
  SettingsScreen(
    SettingsView(
      current,
      remember(context) { versionName(context) },
      updates,
      pictureInPicture = current.pictureInPicture.takeIf { pipOffered },
    ),
    SettingsActions(
      onThemeMode = { mode -> update { it.copy(themeMode = mode) } },
      onWallpaperColors = { on -> update { it.copy(useWallpaperColors = on) } },
      onOpenInYouTubeApp = { on -> update { it.copy(openInYouTubeApp = on) } },
      onPictureInPicture = { on -> update { it.copy(pictureInPicture = on) } },
      onShowUpdate = { updates.offer?.let { sheets.showUpdate(it.update, updates.installed, graph.updates, context) } },
      onCheckNow = graph.updates.checkNow,
      onAutoCheck = graph.updates.setAutoCheck,
      onReimport = { nav.go(ImportPick) },
      onOpenLegal = { doc -> sheets.open { LegalSheet(doc, onClose = sheets.close) } },
      onExport = { exporter.launch(backupFileName(LocalDate.now())) },
      onImportBackup = { importer.launch(arrayOf(JSON, "text/plain", "application/octet-stream")) },
      onDeleteAll = {
        sheets.confirmDeleteAll {
          stopPlayback()
          graph.feeds.pause()
          graph.updates.stop()
          graph.importDraft.value = null
          scope.launch {
            deleteAllData(graph.library, graph.settings, graph.stores, context)
            forgetHomeTabs(graph.library)
            nav.setRoot(Welcome)
            snackbars.show("PlainTube data deleted", null)
          }
        }
      },
    ),
  )
}

private fun Sheets.confirmDeleteAll(onDelete: () -> Unit) = open {
  DeleteAllSheet(
    onKeep = close,
    onDelete = {
      close()
      onDelete()
    },
  )
}

private fun CoroutineScope.exportTo(context: Context, graph: AppGraph, uri: Uri, snackbars: Snackbars) = launch {
  val saved = withContext(Dispatchers.IO) { saveBackup(context, graph, uri) }
  snackbars.show(if (saved != null) "Saved $saved" else "Couldn't save the backup", null)
}

/** Writes a backup to [uri] and returns the file's name, which the user may have changed; null when it failed. */
private suspend fun saveBackup(context: Context, graph: AppGraph, uri: Uri): String? =
  try {
    val text = encodeBackup(graph.library.exportBackup(System.currentTimeMillis()))
    context.contentResolver
      .openOutputStream(uri, "wt")
      ?.use { it.write(text.toByteArray()) }
      ?.let { displayName(context, uri) }
  } catch (_: IOException) {
    null
  } catch (_: SecurityException) {
    null
  }

private fun problemText(problem: BackupProblem?): String =
  when (problem) {
    BackupProblem.NewerApp -> "This backup was made by a newer PlainTube. Update the app, then try again."
    BackupProblem.TooLarge -> "This file is too large to be a PlainTube backup."
    BackupProblem.Unreadable -> "PlainTube couldn't read this file. Choose it again."
    else -> "This isn't a PlainTube backup, or the file is damaged."
  }

/** Counts only what the restore added something to. */
private fun restoredText(plan: RestorePlan): String {
  val folders = plan.folders.count { it.changes }
  val playlists = plan.playlists.count { it.changes }
  return when {
    plan.changesNothing -> "Nothing new to add"
    folders + playlists == 0 -> "Restored ${plural(plan.newChannels.size, "channel")}"
    else -> "Restored ${plural(folders, "folder")} and ${plural(playlists, "playlist")}"
  }
}

private fun CoroutineScope.importFrom(context: Context, graph: AppGraph, uri: Uri, snackbars: Snackbars) = launch {
  val reading = withContext(Dispatchers.IO) { readBackup { context.contentResolver.openInputStream(uri) } }
  val opened = reading.opened
  if (opened == null) {
    snackbars.show(problemText(reading.problem), null)
  } else {
    val added =
      withContext(Dispatchers.IO) {
        graph.library.applyRestore(opened.backup, SameNames.Combine, System.currentTimeMillis())
      }
    snackbars.show(restoredText(added), null)
  }
}
