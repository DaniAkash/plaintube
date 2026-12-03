package com.daniakash.plaintube.screens.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.controls.bringIntoView
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.ui.icons.LucideListPlay
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val ChipWidth = 170.dp

/** The tabs under the video's details; they stay under the player while the open list scrolls. */
@Composable
fun WatchTabsBar(data: WatchData, queued: Int, onTab: (WatchTab) -> Unit, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  val row = rememberLazyListState()
  val selected = data.tabs.indexOf(data.tab)
  // The open tab also changes without a tap here: a video starts, or a folder goes.
  LaunchedEffect(selected) { row.bringIntoView(selected) }
  Column(modifier.fillMaxWidth().background(colors.bg).padding(top = 6.dp)) {
    LazyRow(
      Modifier.fillMaxWidth().padding(bottom = 8.dp).semantics { contentDescription = "Lists" },
      state = row,
      contentPadding = PaddingValues(horizontal = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Without keys the row stays at its start when the Queue tab comes in front, instead of hiding it to the left.
      items(data.tabs) { tab ->
        val folder = (tab as? WatchTab.Folder)?.let { t -> data.folders.firstOrNull { it.folder.id == t.id }?.folder }
        PlainChip(
          when (tab) {
            WatchTab.Queue -> "Queue"
            WatchTab.Channel -> data.source.creatorName
            WatchTab.NoFolder -> "No folder"
            is WatchTab.Folder -> folder?.name.orEmpty()
          },
          selected = tab == data.tab,
          onClick = { onTab(tab) },
          modifier = Modifier.widthIn(max = ChipWidth).defaultMinSize(minHeight = 40.dp),
          dot = folder?.let { colors.folders.getValue(folderColorOf(it.color)) },
          icon = LucideListPlay.takeIf { tab == WatchTab.Queue },
          count = queued.takeIf { tab == WatchTab.Queue && it > 1 },
        )
      }
    }
    HorizontalDivider(color = colors.line)
  }
}
