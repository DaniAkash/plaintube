package com.daniakash.plaintube.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.daniakash.plaintube.components.attribution.DevelopedWithYouTube
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.feedback.Banner
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.ui.icons.LucideFolder
import com.daniakash.plaintube.ui.motion.LocalScrollTip
import com.daniakash.plaintube.ui.motion.RevealOnce
import com.daniakash.plaintube.ui.motion.rememberScrollTip
import com.daniakash.plaintube.ui.theme.plainTubeColors

/**
 * Newest uploads from followed creators, nothing else: folder chips to narrow it, a nudge to sort, videos to pick up
 * again, and the whole feed by upload date. A fixed status line on top says how checking for new videos is going; pull
 * down to check now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(data: HomeData, now: Long, actions: HomeActions, modifier: Modifier = Modifier) {
  val tip = rememberScrollTip()
  val seen = remember(data.folderId) { mutableSetOf<Any>() }
  CompositionLocalProvider(LocalScrollTip provides tip.tilt) {
    Column(modifier.fillMaxSize()) {
      RefreshStatusLine(data.status, now)
      PullToRefreshBox(
        isRefreshing = false,
        onRefresh = actions.onRefresh,
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) {
        LazyColumn(
          Modifier.fillMaxSize().nestedScroll(tip.connection),
          contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 28.dp),
        ) {
          item(key = "chips") { FolderChips(data, actions.onChip) }
          if (data.unsorted > 0) {
            item(key = "unsorted") {
              Banner(
                unsortedText(data.unsorted),
                LucideFolder,
                onClick = actions.onSort,
                modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
              )
            }
          }
          pickUp(data.pickUp, now, actions)
          item(key = "newest") { Section("Newest first", "Upload date is the whole ranking.") }
          feed(data, now, seen, actions)
          if (!data.feed.isFirstLoad()) item(key = "end") { EndOfFeed() }
        }
      }
    }
  }
}

private fun LazyListScope.pickUp(rows: List<FeedRow>, now: Long, actions: HomeActions) {
  if (rows.isEmpty()) return
  item(key = "pickup") {
    Column {
      Section("Pick up where you left off")
      LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
        items(rows, key = { it.video.id }) { row ->
          SmallVideoCard(row, now, onPlay = { actions.onPlay(row) }, modifier = Modifier.width(190.dp))
        }
      }
    }
  }
}

/** Nothing to show yet because the first page is still loading, as after a folder chip changes. */
private fun LazyPagingItems<FeedRow>.isFirstLoad(): Boolean = itemCount == 0 && loadState.refresh is LoadState.Loading

private fun LazyListScope.feed(data: HomeData, now: Long, seen: MutableSet<Any>, actions: HomeActions) {
  val feed = data.feed
  if (feed.itemCount == 0 && !feed.isFirstLoad()) {
    item(key = "empty") { EmptyFeed(inFolder = data.folderId != null) }
    return
  }
  items(feed.itemCount, key = feed.itemKey { it.video.id }) { index ->
    val row = feed[index] ?: return@items
    RevealOnce(row.video.id, seen, LocalScrollTip.current, Modifier.padding(bottom = 20.dp)) {
      VideoCard(
        row,
        now,
        onPlay = { actions.onPlay(row) },
        onCreator = row.video.creatorId?.let { id -> { actions.onCreator(id) } },
      )
    }
  }
}

@Composable
private fun FolderChips(data: HomeData, onChip: (Long?) -> Unit) {
  val colors = plainTubeColors
  LazyRow(
    Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp).semantics { contentDescription = "Filter by folder" },
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    item(key = "all") { PlainChip("All", selected = data.folderId == null, onClick = { onChip(null) }) }
    items(data.folders, key = { it.folder.id }) { summary ->
      val id = summary.folder.id
      PlainChip(
        summary.folder.name,
        selected = data.folderId == id,
        onClick = { onChip(id) },
        dot = colors.folders.getValue(folderColorOf(summary.folder.color)),
      )
    }
  }
}

@Composable
private fun Section(title: String, note: String? = null) {
  Row(
    Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.Bottom,
  ) {
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
    if (note != null) {
      Text(note, style = MaterialTheme.typography.bodySmall, color = plainTubeColors.faint, textAlign = TextAlign.End)
    }
  }
}

@Composable
private fun EmptyFeed(inFolder: Boolean) {
  EmptyNote(
    title = "Nothing here yet",
    body =
      if (inFolder) "This folder has no creators. Add some from Folders."
      else "New uploads arrive from your creators' public feeds when you are online. Pull down to check now.",
  )
}

@Composable
private fun EndOfFeed() {
  Column(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      "That is everything from your creators. Nothing else gets added.",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      textAlign = TextAlign.Center,
    )
    DevelopedWithYouTube(Modifier.padding(top = 14.dp))
  }
}
