package com.daniakash.plaintube.screens.playlistedit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.NameField
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.components.playlist.COVER_SLOTS
import com.daniakash.plaintube.components.playlist.MosaicCover
import com.daniakash.plaintube.components.playlist.playlistSubtitle
import com.daniakash.plaintube.components.video.PLAYLIST_NAME_MAX
import com.daniakash.plaintube.components.video.VideoRow
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.PlaylistEntity
import com.daniakash.plaintube.ui.icons.LucideCheck
import com.daniakash.plaintube.ui.icons.LucideChevronDown
import com.daniakash.plaintube.ui.icons.LucideChevronUp
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.icons.LucidePlus
import com.daniakash.plaintube.ui.icons.LucideX
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private const val COVER_WIDTH = 0.6f

/**
 * Builds a playlist: its name, the videos in it with move and remove, Play this playlist, then the user's own library
 * to add from, searchable and filtered by folder.
 */
@Composable
fun PlaylistEditScreen(
  playlist: PlaylistEntity,
  data: PlaylistEditData,
  filter: LibraryFilter,
  now: Long,
  actions: PlaylistEditActions,
  modifier: Modifier = Modifier,
) {
  val inside = data.items.map { it.video.id }.toSet()
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp)) {
    item(key = "head") { Head(playlist, data.items, actions) }
    if (data.items.isEmpty()) {
      item(key = "empty") { Note("Tap the plus on any video below to stack it here.") }
    } else {
      itemsIndexed(data.items, key = { _, row -> "in-${row.video.id}" }) { index, row ->
        PlaylistItem(row, index, data.items.size, now, actions)
      }
    }
    item(key = "play") {
      Key(
        "Play this playlist",
        actions.onPlay,
        Modifier.padding(top = 12.dp),
        KeyStyle.Primary,
        KeySize.Wide,
        icon = LucidePlay,
        enabled = data.items.isNotEmpty(),
      )
    }
    addSection(data, filter, inside, now, actions)
  }
}

@Composable
private fun Head(playlist: PlaylistEntity, items: List<FeedRow>, actions: PlaylistEditActions) {
  var name by rememberSaveable(playlist.id) { mutableStateOf(playlist.name) }
  Column {
    Box(Modifier.fillMaxWidth().height(212.dp), contentAlignment = Alignment.Center) {
      MosaicCover(items.take(COVER_SLOTS).map { it.video.id }, Modifier.fillMaxWidth(COVER_WIDTH), large = true)
    }
    NameField(
      name,
      {
        name = it
        actions.onRename(it)
      },
      label = "Playlist name",
      placeholder = "Untitled playlist",
      maxLength = PLAYLIST_NAME_MAX,
      modifier = Modifier.fillMaxWidth(),
    )
    Section("In this playlist", playlistSubtitle(items.size, items.sumOf { it.video.durationSec ?: 0 }))
  }
}

private fun LazyListScope.addSection(
  data: PlaylistEditData,
  filter: LibraryFilter,
  inside: Set<String>,
  now: Long,
  actions: PlaylistEditActions,
) {
  item(key = "add-head") {
    Column {
      Section("Add videos", "From your library only.", Modifier.padding(top = 6.dp))
      NameField(
        filter.text,
        { actions.onFilter(filter.copy(text = it)) },
        label = "Search your library",
        placeholder = "Search your library",
        maxLength = PLAYLIST_NAME_MAX,
        modifier = Modifier.fillMaxWidth(),
      )
      FolderChips(data, filter, actions)
    }
  }
  if (data.results.isEmpty()) {
    item(key = "no-results") { Note("Nothing in your library matches that.") }
  } else {
    items(data.results, key = { "lib-${it.video.id}" }) { row ->
      val on = row.video.id in inside
      VideoRow(row, now, onPlay = null, thumbWidth = 92.dp) { AddButton(on) { actions.onToggle(row.video.id) } }
    }
  }
}

@Composable
private fun FolderChips(data: PlaylistEditData, filter: LibraryFilter, actions: PlaylistEditActions) {
  val colors = plainTubeColors
  Row(
    Modifier.padding(top = 10.dp, bottom = 4.dp).horizontalScroll(rememberScrollState()).selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    PlainChip("All", selected = filter.folderId == null, onClick = { actions.onFilter(filter.copy(folderId = null)) })
    data.folders.forEach { summary ->
      val id = summary.folder.id
      PlainChip(
        summary.folder.name,
        selected = filter.folderId == id,
        onClick = { actions.onFilter(filter.copy(folderId = id)) },
        dot = colors.folders.getValue(folderColorOf(summary.folder.color)),
      )
    }
  }
}

@Composable
private fun PlaylistItem(row: FeedRow, index: Int, count: Int, now: Long, actions: PlaylistEditActions) {
  val colors = plainTubeColors
  VideoRow(
    row,
    now,
    onPlay = null,
    thumbWidth = 92.dp,
    lead = {
      Text(
        "${index + 1}",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = colors.faint,
        textAlign = TextAlign.End,
        modifier = Modifier.width(16.dp),
      )
    },
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      MiniButton(LucideChevronUp, "Move up", enabled = index > 0) { actions.onMove(index, -1) }
      MiniButton(LucideChevronDown, "Move down", enabled = index < count - 1) { actions.onMove(index, 1) }
      MiniButton(LucideX, "Remove from playlist") { actions.onToggle(row.video.id) }
    }
  }
}

@Composable
private fun MiniButton(
  icon: ImageVector,
  label: String,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  PlainIconButton(icon, label, onClick, Modifier.size(32.dp), enabled = enabled)
}

@Composable
private fun AddButton(on: Boolean, onToggle: () -> Unit) {
  val colors = plainTubeColors
  val surface =
    if (on) Modifier.background(colors.primary, CircleShape)
    else
      Modifier.shadowS1(CircleShape, colors)
        .background(colors.surface, CircleShape)
        .border(1.dp, colors.line, CircleShape)
  Box(
    Modifier.size(36.dp)
      .then(surface)
      .clip(CircleShape)
      .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
      .semantics { contentDescription = if (on) "Remove from playlist" else "Add to playlist" },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      if (on) LucideCheck else LucidePlus,
      contentDescription = null,
      tint = if (on) colors.primaryInk else colors.text,
      modifier = Modifier.size(18.dp),
    )
  }
}

@Composable
private fun Section(title: String, detail: String, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
    Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.faint)
  }
}

@Composable
private fun Note(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = plainTubeColors.muted,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
  )
}
