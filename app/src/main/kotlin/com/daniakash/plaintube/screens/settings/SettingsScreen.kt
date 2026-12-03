package com.daniakash.plaintube.screens.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.attribution.DevelopedWithYouTube
import com.daniakash.plaintube.components.attribution.YOUTUBE_HOME
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.SwitchRow
import com.daniakash.plaintube.components.legal.LegalLinks
import com.daniakash.plaintube.components.legal.LinkTile
import com.daniakash.plaintube.modules.handoff.openInBrowser
import com.daniakash.plaintube.modules.handoff.openInYouTube
import com.daniakash.plaintube.modules.legal.LegalDoc
import com.daniakash.plaintube.modules.settings.AppSettings
import com.daniakash.plaintube.modules.settings.ThemeMode
import com.daniakash.plaintube.modules.updates.RELEASES_URL
import com.daniakash.plaintube.modules.updates.REPO_URL
import com.daniakash.plaintube.modules.updates.UpdateStatus
import com.daniakash.plaintube.ui.format.shortDate
import com.daniakash.plaintube.ui.icons.BrandMark
import com.daniakash.plaintube.ui.icons.LucideDownload
import com.daniakash.plaintube.ui.icons.LucideExternalLink
import com.daniakash.plaintube.ui.icons.LucideFileText
import com.daniakash.plaintube.ui.icons.LucideRotateCcw
import com.daniakash.plaintube.ui.icons.LucideTrash
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS2

private val CardShape = RoundedCornerShape(20.dp)

/** What About and settings shows; [pictureInPicture] is null where picture-in-picture is not offered. */
data class SettingsView(
  val settings: AppSettings,
  val version: String,
  val updates: UpdateStatus,
  val pictureInPicture: Boolean? = null,
)

/** What About and settings can change or open. */
data class SettingsActions(
  val onThemeMode: (ThemeMode) -> Unit,
  val onWallpaperColors: (Boolean) -> Unit,
  val onOpenInYouTubeApp: (Boolean) -> Unit,
  val onPictureInPicture: (Boolean) -> Unit,
  val onShowUpdate: () -> Unit,
  val onCheckNow: () -> Unit,
  val onAutoCheck: (Boolean) -> Unit,
  val onReimport: () -> Unit,
  val onOpenLegal: (LegalDoc) -> Unit,
  val onBackUp: () -> Unit,
  val onRestore: () -> Unit,
  val onDeleteAll: () -> Unit,
)

private val HowItWorks =
  listOf(
    "Playback" to
      "Videos play in YouTube's embedded player, with its controls and ads. Playback pauses when the video is out " +
        "of sight.",
    "New videos" to
      "PlainTube reads each channel's public feed on youtube.com while the app is open. Busy channels are checked " +
        "every few hours, quiet ones weekly. Pull down on Home to check that tab's channels.",
  )

private val FeatureLimit =
  listOf(
    "Shorts and recommendations" to
      "PlainTube leaves them out so you see only the channels you follow. This limit is PlainTube's choice, not " +
        "YouTube's.",
  )

/** About and settings: the look, what PlainTube is and how it works, playback, your data and the legal texts. */
@Composable
fun SettingsScreen(view: SettingsView, actions: SettingsActions, modifier: Modifier = Modifier) {
  val settings = view.settings
  val context = LocalContext.current
  Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
    Appearance(settings, actions)
    SettingsSection("About")
    About(view, actions)
    UpdateChecks(view.updates, actions.onAutoCheck, actions.onCheckNow)
    SettingsSection("How PlainTube works")
    PointList(HowItWorks)
    PointList(FeatureLimit)
    Key(
      "Open YouTube",
      onClick = { openInYouTube(context, YOUTUBE_HOME) },
      size = KeySize.Small,
      icon = LucideExternalLink,
      modifier = Modifier.padding(top = 10.dp),
    )
    SettingsSection("Playback")
    SwitchRow(
      "Open videos in the YouTube app",
      checked = settings.openInYouTubeApp,
      onCheckedChange = actions.onOpenInYouTubeApp,
      detail = "For Premium features like background play.",
    )
    view.pictureInPicture?.let { on -> PictureInPictureRow(on, actions.onPictureInPicture) }
    SettingsSection("Your data")
    LinkTile(
      LucideDownload,
      "Back up folders and playlists",
      "Saves a file. Keep a copy somewhere other than this phone.",
      detailLines = Int.MAX_VALUE,
      onClick = actions.onBackUp,
    )
    LinkTile(LucideRotateCcw, "Restore a backup", "Shows what is in the file first.", onClick = actions.onRestore)
    LinkTile(
      LucideFileText,
      "Import from Takeout again",
      listOfNotNull("Keeps your folders.", settings.lastImportAt?.let { "Last import ${shortDate(it)}." })
        .joinToString(" "),
      onClick = actions.onReimport,
    )
    LinkTile(LucideTrash, "Delete all PlainTube data", null, onClick = actions.onDeleteAll)
    SettingsSection("Legal")
    LegalLinks(onOpen = actions.onOpenLegal)
    Spacer(Modifier.height(28.dp))
  }
}

@Composable
private fun Appearance(settings: AppSettings, actions: SettingsActions) {
  SettingsSection("Appearance", Modifier.padding(top = 0.dp))
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    SwitchRow(
      "Use wallpaper colours",
      checked = settings.useWallpaperColors,
      onCheckedChange = actions.onWallpaperColors,
    )
  }
  ControlLabel("Theme")
  Segmented(
    listOf(ThemeMode.System to "System", ThemeMode.Light to "Light", ThemeMode.Dark to "Dark"),
    selected = settings.themeMode,
    onSelect = actions.onThemeMode,
  )
}

@Composable
private fun About(view: SettingsView, actions: SettingsActions) {
  val colors = plainTubeColors
  val context = LocalContext.current
  Column(Modifier.fillMaxWidth().shadowS2(CardShape, colors).background(colors.surface, CardShape).padding(15.dp)) {
    Row(
      Modifier.padding(bottom = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BrandMark(size = 46.dp)
      Column {
        Text("PlainTube", style = displayStyle(weight = 700, size = 18f, lineHeight = 1.15f, tracking = 0.sp))
        Text(
          listOf("Version", view.version).filter { it.isNotEmpty() }.joinToString(" "),
          style = MaterialTheme.typography.bodySmall,
          color = colors.muted,
        )
      }
    }
    UpdateRow(view.updates, actions.onShowUpdate, actions.onCheckNow)
    FactRow("Where to get it", "GitHub") { openInBrowser(context, RELEASES_URL) }
    FactRow("Source code", "GitHub") { openInBrowser(context, REPO_URL) }
    FactRow("License", "GPL-3.0-or-later")
    FactRow("Tracking", "None")
    FactRow("Account", "Not needed")
    FactRow("Permissions", "Network")
    SettingsNote("PlainTube is not affiliated with or endorsed by YouTube.", Modifier.padding(top = 10.dp))
    DevelopedWithYouTube(Modifier.padding(top = 6.dp))
  }
}
