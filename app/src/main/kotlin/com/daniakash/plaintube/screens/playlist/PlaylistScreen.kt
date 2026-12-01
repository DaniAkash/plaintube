package com.daniakash.plaintube.screens.playlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.attribution.DevelopedWithYouTube
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.playlist.COVER_SLOTS
import com.daniakash.plaintube.components.playlist.MosaicCover
import com.daniakash.plaintube.components.playlist.playlistSubtitle
import com.daniakash.plaintube.components.video.VideoRow
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.PlaylistSummary
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.icons.LucideShuffle
import com.daniakash.plaintube.ui.theme.plainTubeColors

private const val COVER_WIDTH = 0.66f

/** One playlist: its cover, Play in order and Shuffle, then its videos in order. */
@Composable
fun PlaylistScreen(
  summary: PlaylistSummary,
  rows: List<FeedRow>,
  now: Long,
  actions: PlaylistActions,
  modifier: Modifier = Modifier,
) {
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp)) {
    item(key = "header") { Header(summary, rows.take(COVER_SLOTS).map { it.video.id }, actions) }
    if (rows.isEmpty()) {
      item(key = "empty") { NothingHere(actions.onEdit) }
    } else {
      itemsIndexed(rows, key = { _, row -> row.video.id }) { index, row ->
        VideoRow(row, now, onPlay = { actions.onPlayAt(index) })
      }
      item(key = "attribution") {
        Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
          DevelopedWithYouTube()
        }
      }
    }
  }
}

@Composable
private fun Header(summary: PlaylistSummary, cover: List<String>, actions: PlaylistActions) {
  val playlist = summary.playlist
  val empty = cover.isEmpty()
  Column {
    Box(Modifier.fillMaxWidth().height(228.dp), contentAlignment = Alignment.Center) {
      MosaicCover(cover, Modifier.fillMaxWidth(COVER_WIDTH), large = true)
    }
    Text(
      playlistSubtitle(summary.videoCount, summary.totalSec) +
        if (playlist.source == "takeout") ", imported from Takeout" else "",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(Modifier.padding(top = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
      Key(
        "Play in order",
        actions.onPlayAll,
        Modifier.weight(1f),
        KeyStyle.Primary,
        icon = LucidePlay,
        enabled = !empty,
      )
      Key("Shuffle", actions.onShuffle, Modifier.weight(1f), icon = LucideShuffle, enabled = !empty)
    }
  }
}

@Composable
private fun NothingHere(onEdit: () -> Unit) {
  Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("Nothing here yet", style = MaterialTheme.typography.titleSmall)
    Text(
      "Add videos from any folder.",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
    )
    Key("Add videos", onClick = onEdit)
  }
}
