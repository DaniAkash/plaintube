package com.daniakash.plaintube.screens.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.attribution.DevelopedWithYouTube
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.video.VideoRow
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** What was watched on this phone, newest first; it marks videos and never picks what comes next. */
@Composable
fun HistoryScreen(
  rows: List<FeedRow>,
  total: Int,
  now: Long,
  onPlay: (FeedRow) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = plainTubeColors
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp)) {
    item(key = "note") {
      Text(
        "Kept on this phone. It only marks what you have seen, and never decides what you see next.",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.muted,
        modifier = Modifier.padding(bottom = 8.dp),
      )
    }
    if (rows.isEmpty()) {
      item(key = "empty") { Nothing() }
    } else {
      items(rows, key = { it.video.id }) { row -> VideoRow(row, now, onPlay = { onPlay(row) }) }
      item(key = "end") {
        Column(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
          if (total > rows.size) {
            Text(
              "Showing your latest ${rows.size} of $total.",
              style = MaterialTheme.typography.bodySmall,
              color = colors.faint,
              modifier = Modifier.padding(bottom = 10.dp),
            )
          }
          DevelopedWithYouTube()
        }
      }
    }
  }
}

@Composable
private fun Nothing() {
  Box(Modifier.fillMaxWidth().padding(top = 18.dp), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text("Nothing here", style = MaterialTheme.typography.titleSmall)
      Text(
        "Videos you watch will show up here.",
        style = MaterialTheme.typography.bodyMedium,
        color = plainTubeColors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 4.dp),
      )
    }
  }
}

/** Confirms clearing the watch history, and says it stays on this phone. */
@Composable
fun ColumnScope.ClearHistorySheet(onKeep: () -> Unit, onClear: () -> Unit) {
  val colors = plainTubeColors
  Text(
    "Clear your history?",
    style = MaterialTheme.typography.titleLarge,
    color = colors.text,
    modifier = Modifier.semantics { heading() },
  )
  Text(
    "This removes the watched marks on this phone. It does not touch your Google account.",
    style = MaterialTheme.typography.bodyMedium,
    color = colors.muted,
    modifier = Modifier.padding(top = 4.dp),
  )
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Keep it", onClick = onKeep, modifier = Modifier.weight(1f))
    Key("Clear history", onClick = onClear, modifier = Modifier.weight(1f))
  }
}
