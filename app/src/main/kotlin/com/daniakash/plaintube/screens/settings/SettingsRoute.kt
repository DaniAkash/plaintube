package com.daniakash.plaintube.screens.settings

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.ImportPick
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.legal.LegalSheet
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.modules.settings.AppSettings
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import kotlinx.coroutines.launch

/** The installed version name, or empty when the system does not say. */
fun versionName(context: Context): String =
  try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
  } catch (_: PackageManager.NameNotFoundException) {
    ""
  }

@Composable
fun SettingsRoute(nav: Navigator) {
  val store = appGraph.settings
  val context = LocalContext.current
  val sheets = LocalSheets.current
  val scope = rememberCoroutineScope()
  val settings by remember(store) { store.appSettings() }.collectAsStateWithLifecycle(null)
  val current = settings ?: return
  fun update(change: (AppSettings) -> AppSettings) {
    scope.launch { store.updateSettings(change) }
  }
  SettingsScreen(
    SettingsView(current, remember(context) { versionName(context) }),
    SettingsActions(
      onThemeMode = { mode -> update { it.copy(themeMode = mode) } },
      onWallpaperColors = { on -> update { it.copy(useWallpaperColors = on) } },
      onOpenInYouTubeApp = { on -> update { it.copy(openInYouTubeApp = on) } },
      onPictureInPicture = { on -> update { it.copy(pictureInPicture = on) } },
      onReimport = { nav.go(ImportPick) },
      onOpenLegal = { doc -> sheets.open { LegalSheet(doc, onClose = sheets.close) } },
    ),
  )
}
