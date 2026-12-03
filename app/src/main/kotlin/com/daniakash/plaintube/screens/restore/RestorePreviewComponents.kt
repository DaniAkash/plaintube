package com.daniakash.plaintube.screens.restore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.modules.data.Backup
import com.daniakash.plaintube.modules.data.BackupCreator
import com.daniakash.plaintube.modules.data.FolderRestore
import com.daniakash.plaintube.modules.data.PlaylistRestore
import com.daniakash.plaintube.modules.data.RestorePlan
import com.daniakash.plaintube.modules.data.SameNames
import com.daniakash.plaintube.modules.takeout.coinColor
import com.daniakash.plaintube.screens.importing.CountTile
import com.daniakash.plaintube.screens.settings.Segmented
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.format.shortDate
import com.daniakash.plaintube.ui.icons.LucideListPlay
import com.daniakash.plaintube.ui.theme.PillShape
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1
import java.time.Instant
import java.time.format.DateTimeParseException

private val CardShape = RoundedCornerShape(18.dp)
private val ArtShape = RoundedCornerShape(12.dp)
private val ArtSize = 40.dp
private val TagWidth = 150.dp
private const val ALREADY_HERE = "Already here"

/** "Saved Dec 3. Nothing on this phone is removed."; without the date when a hand-edited file has none. */
fun savedLine(exported: String): String {
  val at =
    try {
      Instant.parse(exported).toEpochMilli()
    } catch (_: DateTimeParseException) {
      null
    } catch (_: ArithmeticException) {
      null
    }
  return listOfNotNull(at?.let { "Saved ${shortDate(it)}." }, "Nothing on this phone is removed.").joinToString(" ")
}

/** Counts only what a restore added something to. */
fun restoredLine(plan: RestorePlan): String {
  val folders = plan.folders.count { it.changes }
  val playlists = plan.playlists.count { it.changes }
  return if (folders + playlists == 0) "Restored ${plural(plan.newChannels.size, "channel")}"
  else "Restored ${plural(folders, "folder")} and ${plural(playlists, "playlist")}"
}

/** How much is in the file. */
@Composable
fun BackupTiles(backup: Backup) {
  Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    listOf(backup.creators.size to "channel", backup.folders.size to "folder", backup.playlists.size to "playlist")
      .forEach { (count, one) -> CountTile(count, if (count == 1) one else one + "s", Modifier.weight(1f)) }
  }
}

/** The choice for names that are in the file and on this phone. */
@Composable
fun SameNamesCard(namesHere: Int, choice: SameNames, onChoose: (SameNames) -> Unit) {
  val colors = plainTubeColors
  Column(
    Modifier.padding(top = 14.dp)
      .fillMaxWidth()
      .shadowS1(CardShape, colors)
      .background(colors.surface, CardShape)
      .padding(13.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      plural(namesHere, "name is", "names are") + " already here",
      style = MaterialTheme.typography.labelLarge,
      color = colors.text,
      modifier = Modifier.semantics { heading() },
    )
    Segmented(listOf(SameNames.Combine to "Combine", SameNames.KeepBoth to "Keep both"), choice, onChoose)
  }
}

private fun tagFor(isNew: Boolean, ownName: String, name: String, added: Int): String =
  when {
    isNew && name != ownName -> "New, as $name"
    isNew -> "New"
    added > 0 -> "Adds $added"
    else -> ALREADY_HERE
  }

@Composable
fun FolderRestoreRow(folder: FolderRestore) {
  val contents =
    listOf(folder.backup.creators.size to "channel", folder.backup.pinned.size to "video")
      .filter { (count, _) -> count > 0 }
      .joinToString(", ") { (count, one) -> plural(count, one) }
  val added = folder.newChannels.size + folder.newVideos.size
  RestoreRow(
    folder.backup.name,
    contents.ifEmpty { "Empty" },
    tagFor(folder.into == null, folder.backup.name, folder.name, added),
  ) {
    val color = plainTubeColors.folders.getValue(folderColorOf(folder.backup.color))
    Box(Modifier.size(ArtSize).background(color, ArtShape))
  }
}

@Composable
fun PlaylistRestoreRow(list: PlaylistRestore) {
  RestoreRow(
    list.backup.name,
    plural(list.backup.videos.size, "video"),
    tagFor(list.into == null, list.backup.name, list.name, list.newVideos.size),
  ) {
    val colors = plainTubeColors
    Box(Modifier.size(ArtSize).background(colors.primarySoft, ArtShape), contentAlignment = Alignment.Center) {
      Icon(LucideListPlay, contentDescription = null, tint = colors.onSoft, modifier = Modifier.size(20.dp))
    }
  }
}

@Composable
fun ChannelRestoreRow(channel: BackupCreator, isNew: Boolean) {
  RestoreRow(
    channel.name,
    if (isNew && channel.hidden) "Hidden" else null,
    if (isNew) "New" else ALREADY_HERE,
  ) {
    CreatorCoin(channel.name, plainTubeColors.folders.getValue(coinColor(channel.id)))
  }
}

/** One thing in the file: its picture, what it is, and what a restore does with it. */
@Composable
private fun RestoreRow(name: String, detail: String?, tag: String, content: @Composable () -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth()
      .semantics(mergeDescendants = true) {}
      .defaultMinSize(minHeight = 52.dp)
      .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    content()
    Column(Modifier.weight(1f)) {
      Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
      if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
    Text(
      tag,
      style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
      color = colors.onSoft,
      textAlign = TextAlign.Center,
      modifier =
        Modifier.widthIn(max = TagWidth).background(colors.primarySoft, PillShape).padding(horizontal = 9.dp, 3.dp),
    )
  }
}
