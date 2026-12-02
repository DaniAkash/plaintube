package com.daniakash.plaintube.screens.creator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.components.video.VideoTile
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.ui.icons.LucidePlus
import com.daniakash.plaintube.ui.theme.MonoStyle
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** One creator: their coin and channel ID, which folders hold them, and their saved videos. */
@Composable
fun CreatorScreen(
  creator: CreatorEntity,
  folders: List<FolderSummary>,
  memberOf: Set<Long>,
  videos: List<VideoEntity>,
  now: Long,
  actions: CreatorActions,
  modifier: Modifier = Modifier,
  gone: Boolean = false,
) {
  LazyVerticalGrid(
    columns = GridCells.Fixed(2),
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    creatorHeader(creator, folders, memberOf, actions, gone)
    if (videos.isEmpty()) {
      item(span = { GridItemSpan(maxLineSpan) }) { NoVideos() }
    } else {
      items(videos, key = { it.id }) { video -> VideoTile(video, null, now, onPlay = { actions.onPlay(video) }) }
    }
    item(span = { GridItemSpan(maxLineSpan) }) {
      Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!creator.hidden) {
          Key("Hide", onClick = actions.onHide, style = KeyStyle.Ghost, modifier = Modifier.weight(1f))
        }
        Key(
          "Remove from PlainTube",
          onClick = actions.onRemove,
          style = KeyStyle.Ghost,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

private fun LazyGridScope.creatorHeader(
  creator: CreatorEntity,
  folders: List<FolderSummary>,
  memberOf: Set<Long>,
  actions: CreatorActions,
  gone: Boolean,
) {
  item(span = { GridItemSpan(maxLineSpan) }) {
    val colors = plainTubeColors
    Column {
      Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CreatorCoin(creator.name, colors.folders.getValue(folderColorOf(creator.color)), size = 66.dp)
        Text(
          creator.name,
          style = displayStyle(weight = 800, size = 25f, lineHeight = 1.05f, tracking = (-0.025).sp),
          textAlign = TextAlign.Center,
        )
        Text(creator.id, style = MonoStyle.copy(fontSize = 11.sp), color = colors.faint)
        if (creator.hidden) HiddenNote(actions.onShow)
        if (gone) {
          Text(
            "YouTube no longer lists this channel. PlainTube checks it once a week.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
            textAlign = TextAlign.Center,
          )
        }
      }
      Section("In these folders")
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        folders.forEach { summary ->
          val id = summary.folder.id
          val on = id in memberOf
          PlainChip(
            summary.folder.name,
            selected = on,
            onClick = { actions.onToggleFolder(id, !on) },
            dot = colors.folders.getValue(folderColorOf(summary.folder.color)),
          )
        }
        PlainChip("New folder", selected = false, onClick = actions.onNewFolder, icon = LucidePlus)
      }
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Section("Videos", Modifier.weight(1f))
        Text("Newest first", style = MaterialTheme.typography.bodySmall, color = colors.faint)
      }
    }
  }
}

/** A hidden channel says so, with the way back. */
@Composable
private fun HiddenNote(onShow: () -> Unit) {
  Row(
    Modifier.fillMaxWidth()
      .background(plainTubeColors.surface2, RoundedCornerShape(14.dp))
      .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      "Hidden from Home and folders.",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      modifier = Modifier.weight(1f),
    )
    Key("Show again", onClick = onShow, style = KeyStyle.Primary, size = KeySize.Small)
  }
}

@Composable
private fun Section(title: String, modifier: Modifier = Modifier) {
  Text(
    title,
    style = MaterialTheme.typography.titleSmall,
    modifier = modifier.padding(top = 18.dp, bottom = 10.dp).semantics { heading() },
  )
}

@Composable
private fun NoVideos() {
  Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("No videos saved yet", style = MaterialTheme.typography.titleSmall)
    Text(
      "New uploads arrive from this channel's public feed when you are online. No sign-in needed.",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp),
    )
  }
}
