package com.daniakash.plaintube.components.video

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.NameField
import com.daniakash.plaintube.ui.icons.LucideBan
import com.daniakash.plaintube.ui.icons.LucideCheck
import com.daniakash.plaintube.ui.icons.LucideClock
import com.daniakash.plaintube.ui.icons.LucideExternalLink
import com.daniakash.plaintube.ui.icons.LucideFolder
import com.daniakash.plaintube.ui.icons.LucideListPlay
import com.daniakash.plaintube.ui.icons.LucideListPlus
import com.daniakash.plaintube.ui.icons.LucideSkipForward
import com.daniakash.plaintube.ui.icons.LucideUser
import com.daniakash.plaintube.ui.icons.LucideX
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** Opens the menu for a video, by ID. The shell provides it; screens put a More options button on each video. */
val LocalVideoMenu = staticCompositionLocalOf<(String) -> Unit> { {} }

private val RowShape = RoundedCornerShape(14.dp)
private val CheckShape = RoundedCornerShape(8.dp)
private val BadgeShape = RoundedCornerShape(999.dp)
private const val VIA_CREATOR_ALPHA = 0.6f

/** Playlist names stay short enough for a cover caption. */
const val PLAYLIST_NAME_MAX = 40

/**
 * What the video menu offers; [onPlayNext] and [onPlayLast] are null for the video that plays, [onUnqueue] for one that
 * is not queued, [onCreator] and [onHideChannel] when the channel is unknown.
 */
data class VideoMenuActions(
  val onPlayNext: (() -> Unit)?,
  val onPlayLast: (() -> Unit)?,
  val onUnqueue: (() -> Unit)?,
  val onAddToPlaylist: () -> Unit,
  val onSaveToFolder: () -> Unit,
  val onToggleWatchLater: () -> Unit,
  val onToggleWatched: () -> Unit,
  val onCreator: (() -> Unit)?,
  val onOpenInYouTube: () -> Unit,
  val onHideChannel: (() -> Unit)? = null,
)

/** Where a video stands: whether it is watched and whether it is saved to Watch later. */
data class VideoMarks(val watched: Boolean, val inWatchLater: Boolean)

/** The menu behind a video's More options button. */
@Composable
fun ColumnScope.VideoMenuSheet(title: String, creatorName: String?, marks: VideoMarks, actions: VideoMenuActions) {
  SheetHeading(title, creatorName, size = 17f)
  Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    if (actions.onPlayNext != null) MenuRow(LucideSkipForward, "Play next", actions.onPlayNext)
    if (actions.onPlayLast != null) MenuRow(LucideListPlay, "Play last", actions.onPlayLast)
    if (actions.onUnqueue != null) MenuRow(LucideX, "Remove from queue", actions.onUnqueue)
    MenuRow(LucideListPlus, "Add to playlist", actions.onAddToPlaylist)
    MenuRow(LucideFolder, "Save to folder", actions.onSaveToFolder)
    MenuRow(
      LucideClock,
      if (marks.inWatchLater) "Remove from Watch later" else "Watch later",
      actions.onToggleWatchLater,
    )
    MenuRow(LucideCheck, if (marks.watched) "Mark as not watched" else "Mark as watched", actions.onToggleWatched)
    if (actions.onCreator != null && creatorName != null) MenuRow(LucideUser, "Go to $creatorName", actions.onCreator)
    if (actions.onHideChannel != null) MenuRow(LucideBan, "Hide channel", actions.onHideChannel)
    MenuRow(LucideExternalLink, "Open in YouTube", actions.onOpenInYouTube)
  }
}

/** One folder in the Save to folder sheet; [viaCreator] folders already hold the video through its creator. */
data class FolderPick(val id: Long, val name: String, val checked: Boolean, val viaCreator: Boolean)

/** Keeps one video in chosen folders, even when its creator lives somewhere else. */
@Composable
fun ColumnScope.SaveToFolderSheet(picks: List<FolderPick>, onToggle: (Long, Boolean) -> Unit, onDone: () -> Unit) {
  SheetHeading("Save to folder", "Adds only this video to the folder.")
  Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    if (picks.isEmpty()) {
      Text("No folders yet.", style = MaterialTheme.typography.bodyMedium, color = plainTubeColors.muted)
    }
    picks.forEach { pick -> FolderCheckRow(pick, onToggle) }
  }
  Key(
    "Done",
    onClick = onDone,
    style = KeyStyle.Primary,
    size = KeySize.Wide,
    modifier = Modifier.padding(top = 14.dp),
  )
}

/** One playlist in the Add to playlist sheet. */
data class PlaylistPick(val id: String, val name: String, val count: Int, val checked: Boolean)

/** Puts one video in any playlists, or starts a new playlist with it. */
@Composable
fun ColumnScope.AddToPlaylistSheet(
  title: String,
  picks: List<PlaylistPick>,
  onToggle: (String, Boolean) -> Unit,
  onCreate: (String) -> Unit,
  onDone: () -> Unit,
) {
  var name by remember { mutableStateOf("") }
  SheetHeading("Add to playlist", title)
  Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    picks.forEach { pick ->
      CheckRow(pick.name, pick.checked, enabled = true, badge = pick.count.toString()) { onToggle(pick.id, it) }
    }
  }
  Row(
    Modifier.fillMaxWidth().padding(top = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    NameField(
      name,
      { name = it },
      label = "New playlist name",
      placeholder = "New playlist",
      maxLength = PLAYLIST_NAME_MAX,
      modifier = Modifier.weight(1f),
      onDone = { if (name.isNotBlank()) onCreate(name.trim()) },
    )
    Key("Add", onClick = { onCreate(name.trim()) }, enabled = name.isNotBlank())
  }
  Key(
    "Done",
    onClick = onDone,
    style = KeyStyle.Primary,
    size = KeySize.Wide,
    modifier = Modifier.padding(top = 14.dp),
  )
}

/**
 * Hands one video to the YouTube app, where Premium features such as background play work. [fromButton] is true when
 * the user asked for it; otherwise the "Open videos in the YouTube app" setting sent the video here.
 */
@Composable
fun ColumnScope.HandoffSheet(
  videoId: String,
  title: String,
  fromButton: Boolean,
  onStay: () -> Unit,
  onOpen: () -> Unit,
) {
  SheetHeading(
    "Open in YouTube",
    if (fromButton) "This video opens in the YouTube app." else "Your setting opens videos in the YouTube app.",
  )
  Row(
    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    VideoThumb(videoId, ThumbQuality.Medium, shape = RoundedCornerShape(10.dp), modifier = Modifier.width(110.dp))
    Text(
      title,
      style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp),
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key(if (fromButton) "Cancel" else "Play here instead", onClick = onStay)
    Key("Open YouTube", onClick = onOpen, style = KeyStyle.Primary, modifier = Modifier.weight(1f))
  }
}

@Composable
private fun SheetHeading(title: String, subtitle: String?, size: Float = 20f) {
  Text(
    title,
    style = MaterialTheme.typography.titleLarge.copy(fontSize = size.sp),
    color = plainTubeColors.text,
    modifier = Modifier.semantics { heading() },
  )
  if (subtitle != null) {
    Text(
      subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      modifier = Modifier.padding(top = 4.dp),
    )
  }
}

@Composable
private fun MenuRow(icon: ImageVector, text: String, onClick: () -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth()
      .clip(RowShape)
      .clickable(role = Role.Button, onClick = onClick)
      .defaultMinSize(minHeight = 48.dp)
      .padding(horizontal = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = colors.muted, modifier = Modifier.size(22.dp))
    Text(text, style = MaterialTheme.typography.bodyLarge)
  }
}

@Composable
private fun FolderCheckRow(pick: FolderPick, onToggle: (Long, Boolean) -> Unit) {
  CheckRow(
    pick.name,
    pick.checked,
    enabled = !pick.viaCreator,
    badge = if (pick.viaCreator) "Via channel" else null,
    onToggle = { onToggle(pick.id, it) },
  )
}

@Composable
private fun CheckRow(text: String, checked: Boolean, enabled: Boolean, badge: String?, onToggle: (Boolean) -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth()
      .clip(RowShape)
      .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onToggle)
      .defaultMinSize(minHeight = 48.dp)
      .padding(horizontal = 8.dp)
      .alpha(if (enabled) 1f else VIA_CREATOR_ALPHA),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val box =
      if (checked) Modifier.background(colors.primary, CheckShape)
      else Modifier.background(colors.surface, CheckShape).border(1.5.dp, colors.line2, CheckShape)
    Box(Modifier.size(24.dp).then(box), contentAlignment = Alignment.Center) {
      if (checked) {
        Icon(LucideCheck, contentDescription = null, tint = colors.primaryInk, modifier = Modifier.size(15.dp))
      }
    }
    Text(
      text,
      style = MaterialTheme.typography.bodyLarge,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (badge != null) {
      Text(
        badge,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
        color = colors.muted,
        modifier = Modifier.background(colors.surface2, BadgeShape).padding(horizontal = 7.dp, vertical = 4.dp),
      )
    }
  }
}
