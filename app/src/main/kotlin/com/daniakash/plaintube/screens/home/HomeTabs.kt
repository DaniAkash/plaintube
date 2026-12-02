package com.daniakash.plaintube.screens.home

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** Where the selected tab is in the row of tabs, or null while it has not loaded. */
private fun HomeData.selectedTabIndex(): Int? =
  when (val selected = tab) {
    HomeTab.All -> 0
    is HomeTab.Folder -> folders.indexOfFirst { it.folder.id == selected.id }.takeIf { it >= 0 }?.plus(1)
    HomeTab.Unsorted -> (folders.size + 1).takeIf { unsorted > 0 }
  }

/** The scroll position of the tabs, which brings the selected one into view. */
@Composable
internal fun rememberTabsRow(data: HomeData): LazyListState {
  val row = rememberLazyListState()
  val selected = data.selectedTabIndex()
  // The saved tab is known before the folders are, and they load with no event handler here.
  LaunchedEffect(selected) { if (selected != null) row.bringIntoView(selected) }
  return row
}

/** Centres the item at [index] unless all of it is already in view; an item out of sight is jumped to. */
private suspend fun LazyListState.bringIntoView(index: Int) {
  fun item() = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
  val known = item()
  if (
    known != null &&
      known.offset >= layoutInfo.viewportStartOffset &&
      known.offset + known.size <= layoutInfo.viewportEndOffset
  )
    return
  if (known == null) scrollToItem(index)
  val shown = item() ?: return
  val offCentre = shown.offset + shown.size / 2f - (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
  if (known == null) scrollBy(offCentre) else animateScrollBy(offCentre)
}

/**
 * All, then the folders in their order, then Unsorted last while any channel is not in a folder. The row scrolls from
 * one edge of the screen to the other.
 */
@Composable
internal fun FolderChips(data: HomeData, row: LazyListState, onTab: (HomeTab) -> Unit) {
  val colors = plainTubeColors
  LazyRow(
    Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics { contentDescription = "Filter by folder" },
    state = row,
    contentPadding = PaddingValues(horizontal = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    item(key = "all") { PlainChip("All", selected = data.tab == HomeTab.All, onClick = { onTab(HomeTab.All) }) }
    items(data.folders, key = { it.folder.id }) { summary ->
      val tab = HomeTab.Folder(summary.folder.id)
      PlainChip(
        summary.folder.name,
        selected = data.tab == tab,
        onClick = { onTab(tab) },
        dot = colors.folders.getValue(folderColorOf(summary.folder.color)),
      )
    }
    if (data.unsorted > 0) {
      item(key = "unsorted") {
        PlainChip("Unsorted", selected = data.tab == HomeTab.Unsorted, onClick = { onTab(HomeTab.Unsorted) })
      }
    }
  }
}
