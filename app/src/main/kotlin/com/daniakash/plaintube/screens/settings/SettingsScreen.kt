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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.attribution.DevelopedWithYouTube
import com.daniakash.plaintube.components.controls.SwitchRow
import com.daniakash.plaintube.components.legal.LegalLinks
import com.daniakash.plaintube.components.legal.LinkTile
import com.daniakash.plaintube.modules.legal.LegalDoc
import com.daniakash.plaintube.modules.settings.AppSettings
import com.daniakash.plaintube.modules.settings.ThemeMode
import com.daniakash.plaintube.ui.icons.BrandMark
import com.daniakash.plaintube.ui.icons.LucideDownload
import com.daniakash.plaintube.ui.icons.LucideFileText
import com.daniakash.plaintube.ui.icons.LucideRotateCcw
import com.daniakash.plaintube.ui.icons.LucideTrash
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS2

private val CardShape = RoundedCornerShape(20.dp)

/** What About and settings shows; [pictureInPicture] is null where picture-in-picture is not offered. */
data class SettingsView(val settings: AppSettings, val version: String, val pictureInPicture: Boolean? = null)

/** What About and settings can change or open. */
data class SettingsActions(
  val onThemeMode: (ThemeMode) -> Unit,
  val onWallpaperColors: (Boolean) -> Unit,
  val onOpenInYouTubeApp: (Boolean) -> Unit,
  val onPictureInPicture: (Boolean) -> Unit,
  val onReimport: () -> Unit,
  val onOpenLegal: (LegalDoc) -> Unit,
  val onExport: () -> Unit,
  val onImportBackup: () -> Unit,
  val onDeleteAll: () -> Unit,
)

private val HowItPlays =
  listOf(
    "In YouTube's own player" to
      "Videos play in the official embedded player, with its controls, never smaller than YouTube allows " +
        "inside the app. A picture-in-picture window is sized by Android.",
    "Ads play as normal" to "PlainTube never blocks, skips or hides them. Creators still get paid.",
    "Only while you can see it" to
      "Leave the app or turn the screen off and the video pauses. Nothing plays in the background.",
    "Premium stays in the YouTube app" to
      "Open any video in the YouTube app with one tap. If you have Premium, its features, such as background play, " +
        "work there.",
    "Nothing is downloaded" to "No video is saved and no sound is pulled out of a video.",
    "You start what plays" to
      "Nothing starts on its own. A queue you start moves on only while the player is on screen, and nothing related " +
        "is ever added to it.",
    "Our limits, not YouTube's" to
      "No Shorts and no recommendations is PlainTube's choice. The YouTube app has the full experience.",
  )

private val HowItChecks =
  listOf(
    "Only while the app is open" to
      "Opening the app checks the creators that are due. Pull down on Home to check now. Nothing runs in the " +
        "background.",
    "Busy creators more often" to
      "Creators who uploaded in the last 2 days are checked every 6 hours, then daily, every 3 days, and weekly " +
        "for quiet ones.",
    "Picks up where it stopped" to
      "Leaving the app pauses checking. Next time it carries on with the creators not checked yet.",
    "Light on YouTube" to
      "Three creators at a time with short pauses, at most 300 each time you open the app and 2,500 requests a day.",
    "Slows down when asked" to
      "If YouTube asks PlainTube to slow down, checking pauses for at least an hour, longer if YouTube asks, even " +
        "after a restart.",
  )

/**
 * About and settings: the look, what PlainTube is, how it plays videos and checks for new ones, playback, your data and
 * the legal texts.
 */
@Composable
fun SettingsScreen(view: SettingsView, actions: SettingsActions, modifier: Modifier = Modifier) {
  val settings = view.settings
  Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
    Appearance(settings, actions)
    SettingsSection("About")
    About(view.version)
    SettingsNote(
      "F-Droid builds every release from the public source code, so you can check what you installed.",
      Modifier.padding(top = 12.dp),
    )
    SettingsSection("How PlainTube plays videos")
    PointList(HowItPlays)
    SettingsSection("How PlainTube checks for new videos")
    PointList(HowItChecks)
    SettingsSection("Playback")
    SwitchRow(
      "Open videos in the YouTube app",
      checked = settings.openInYouTubeApp,
      onCheckedChange = actions.onOpenInYouTubeApp,
      detail = "Handy if you have Premium. Premium features work in YouTube's app.",
    )
    view.pictureInPicture?.let { on -> PictureInPictureRow(on, actions.onPictureInPicture) }
    SettingsSection("Your data")
    SettingsNote(
      "Titles, thumbnails and lengths from YouTube are refreshed at least every 30 days, and anything older is " +
        "deleted.",
    )
    LinkTile(
      LucideDownload,
      "Export folders and playlists",
      "A plain JSON file you can keep or move.",
      actions.onExport,
    )
    LinkTile(
      LucideRotateCcw,
      "Import a backup",
      "Brings back folders and playlists from an export.",
      actions.onImportBackup,
    )
    LinkTile(LucideFileText, "Import a newer Takeout", "Adds what is new, keeps your folders.", actions.onReimport)
    LinkTile(
      LucideTrash,
      "Delete all PlainTube data",
      "Clears this phone. Nothing on YouTube changes.",
      actions.onDeleteAll,
    )
    SettingsSection("Legal")
    LegalLinks(onOpen = actions.onOpenLegal)
    Spacer(Modifier.height(28.dp))
  }
}

@Composable
private fun Appearance(settings: AppSettings, actions: SettingsActions) {
  SettingsSection("Appearance", Modifier.padding(top = 0.dp))
  SettingsNote(
    "On Android 12 and later, the app picks up your wallpaper colours through Material You. Phones without it get " +
      "the default colours.",
  )
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    SwitchRow(
      "Use wallpaper colours",
      checked = settings.useWallpaperColors,
      onCheckedChange = actions.onWallpaperColors,
      detail = "Off uses PlainTube's own colours.",
    )
  }
  ControlLabel("Light or dark")
  Segmented(
    listOf(ThemeMode.System to "System", ThemeMode.Light to "Light", ThemeMode.Dark to "Dark"),
    selected = settings.themeMode,
    onSelect = actions.onThemeMode,
  )
}

@Composable
private fun About(version: String) {
  val colors = plainTubeColors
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
          listOf("Version", version).filter { it.isNotEmpty() }.joinToString(" "),
          style = MaterialTheme.typography.bodySmall,
          color = colors.muted,
        )
      }
    }
    FactRow("Where to get it", "F-Droid")
    FactRow("License", "GPL-3.0-or-later")
    FactRow("Trackers", "None")
    FactRow("Analytics", "None")
    FactRow("Account", "Not needed")
    FactRow("Permissions", "Network")
    FactRow("YouTube", "Works with YouTube. Not affiliated with or endorsed by YouTube.")
    DevelopedWithYouTube(Modifier.padding(top = 12.dp))
    LeadNote(
      "One F-Droid anti-feature, and we think that is fair",
      "Non-Free Network Services: the videos themselves come from YouTube. Everything else runs on your phone.",
      Modifier.padding(top = 10.dp),
    )
  }
}
