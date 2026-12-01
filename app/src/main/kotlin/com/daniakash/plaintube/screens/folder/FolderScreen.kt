package com.daniakash.plaintube.screens.folder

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.folder.FolderCard
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.components.video.VideoTile
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderEntity
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.icons.LucideShuffle
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** What the Folder screen shows: the folder, who is in it, and its videos already filtered and sorted. */
data class FolderView(
  val folder: FolderEntity,
  val creators: List<CreatorEntity>,
  val allVideos: List<VideoEntity>,
  val shown: List<VideoEntity>,
  val sort: FolderSort,
  val creatorFilter: String?,
  val now: Long,
)

/** What the Folder screen can ask for. */
data class FolderActions(
  val onPlayAll: () -> Unit,
  val onShuffle: () -> Unit,
  val onPlay: (VideoEntity) -> Unit,
  val onFilter: (String) -> Unit,
  val onSort: (FolderSort) -> Unit,
  val onEdit: () -> Unit,
)

/** A folder: its paper hero, play and shuffle, a creator filter, sort chips and every video newest first. */
@Composable
fun FolderScreen(view: FolderView, actions: FolderActions, modifier: Modifier = Modifier) {
  val names = view.creators.associate { it.id to it.name }
  LazyVerticalGrid(
    columns = GridCells.Fixed(2),
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    folderHeader(view, actions)
    if (view.shown.isEmpty()) {
      item(span = { GridItemSpan(maxLineSpan) }) { EmptyFolder(actions.onEdit) }
    } else {
      items(view.shown, key = { it.id }) { video ->
        VideoTile(video, video.creatorId?.let(names::get), view.now, onPlay = { actions.onPlay(video) })
      }
    }
  }
}

private fun LazyGridScope.folderHeader(view: FolderView, actions: FolderActions) {
  item(span = { GridItemSpan(maxLineSpan) }) {
    Column {
      Box(Modifier.fillMaxWidth().height(216.dp), contentAlignment = Alignment.Center) {
        FolderCard(
          view.folder.name,
          plainTubeColors.folders.getValue(folderColorOf(view.folder.color)),
          Modifier.width(170.dp),
        )
      }
      Text(
        folderStats(view.creators.size, view.allVideos),
        style = MaterialTheme.typography.bodyMedium,
        color = plainTubeColors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        val empty = view.shown.isEmpty()
        Key("Play all", actions.onPlayAll, Modifier.weight(1f), KeyStyle.Primary, icon = LucidePlay, enabled = !empty)
        Key("Shuffle", actions.onShuffle, Modifier.weight(1f), icon = LucideShuffle, enabled = !empty)
      }
      CreatorFilter(view.creators, view.creatorFilter, actions)
      Row(
        Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FolderSort.entries.forEach { PlainChip(it.label, selected = it == view.sort, onClick = { actions.onSort(it) }) }
      }
    }
  }
}

@Composable
private fun EmptyFolder(onEdit: () -> Unit) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
    Text("This folder is empty", style = MaterialTheme.typography.titleSmall, color = plainTubeColors.text)
    Text(
      "Add a creator and their videos show up here.",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
    )
    Key("Add creators", onClick = onEdit)
  }
}
