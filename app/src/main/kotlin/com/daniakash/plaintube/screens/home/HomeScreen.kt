package com.daniakash.plaintube.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.daniakash.plaintube.components.attribution.DevelopedWithYouTube
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.motion.LocalScrollTip
import com.daniakash.plaintube.ui.motion.RevealOnce
import com.daniakash.plaintube.ui.motion.rememberScrollTip
import com.daniakash.plaintube.ui.theme.plainTubeColors
import java.util.Collections
import kotlinx.coroutines.launch

/**
 * Newest uploads from followed creators, nothing else: folder chips to narrow it, a nudge to sort, videos to pick up
 * again, and the whole feed by upload date. A fixed status line on top says how checking for new videos is going; pull
 * down to check now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(data: HomeData, now: Long, actions: HomeActions, modifier: Modifier = Modifier) {
  val tip = rememberScrollTip()
  val list = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val fresh = rememberNewSinceTop(data, list)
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
          state = list,
          contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 28.dp),
        ) {
          item(key = "chips") { FolderChips(data, actions.onTab) }
          if (data.tab == HomeTab.Unsorted) item(key = "unsorted") { UnsortedHeader(data.unsorted, actions.onSort) }
          pickUp(data.pickUp, now, actions)
          item(key = "newest") { Section("Newest first", "Upload date is the whole ranking.") }
          feed(data, now, actions)
          if (!data.feed.isFirstLoad()) item(key = "end") { EndOfFeed() }
        }
        if (fresh > 0) {
          NewVideosPill(
            fresh,
            onClick = { scope.launch { list.animateScrollToItem(0) } },
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
          )
        }
      }
    }
  }
}

/**
 * How many videos arrived above the newest one the reader last had at the top of the feed, while they were scrolled
 * down. Zero while the list is at the top, where new videos simply appear.
 */
@Composable
private fun rememberNewSinceTop(data: HomeData, list: LazyListState): Int {
  val feed = data.feed
  val newest = if (feed.itemCount > 0) feed.peek(0)?.id else null
  var seenNewest by remember(data.tab) { mutableStateOf(newest) }
  val atTop by remember(list) { derivedStateOf { list.firstVisibleItemIndex == 0 } }
  // The newest card depends on paging loads and the scroll position on the reader, neither of which has an event
  // handler here; this keeps the newest card seen at the top in step with both.
  LaunchedEffect(atTop, newest) { if (atTop || seenNewest == null) seenNewest = newest }
  return if (atTop) 0 else feed.itemSnapshotList.items.indexOfFirst { it.id == seenNewest }.coerceAtLeast(0)
}

private fun LazyListScope.pickUp(cards: List<FeedCard>, now: Long, actions: HomeActions) {
  if (cards.isEmpty()) return
  item(key = "pickup") {
    Column {
      Section("Pick up where you left off")
      LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
        items(cards, key = { it.id }) { card ->
          SmallVideoCard(card, now, onPlay = { actions.onPlay(card) }, modifier = Modifier.width(190.dp))
        }
      }
    }
  }
}

/** Nothing to show yet because the first page is still loading, as after a folder chip changes. */
private fun LazyPagingItems<FeedCard>.isFirstLoad(): Boolean = itemCount == 0 && loadState.refresh is LoadState.Loading

private fun LazyListScope.feed(data: HomeData, now: Long, actions: HomeActions) {
  val feed = data.feed
  if (feed.itemCount == 0 && !feed.isFirstLoad()) {
    item(key = "empty") { EmptyFeed(data, actions.onSort) }
    return
  }
  items(feed.itemCount, key = feed.itemKey { it.id }) { index ->
    val card = feed[index] ?: return@items
    RevealOnce(card.id, revealedCards, LocalScrollTip.current, Modifier.padding(bottom = 20.dp)) {
      VideoCard(
        card,
        now,
        onPlay = { actions.onPlay(card) },
        onCreator = card.creatorId?.let { id -> { actions.onCreator(id) } },
      )
    }
  }
}

/** Cards that already played their entrance, kept for the process so coming back to Home does not replay them. */
private val revealedCards: MutableSet<Any> = Collections.synchronizedSet(mutableSetOf())

@Composable
private fun NewVideosPill(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  Text(
    "${plural(count, "new video")} \u2191",
    style = MaterialTheme.typography.labelMedium,
    color = colors.primaryInk,
    modifier =
      modifier
        .clip(CircleShape)
        .background(colors.primary, CircleShape)
        .clickable(role = Role.Button, onClickLabel = "Go to the newest videos", onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 8.dp),
  )
}

/** All, then the folders in their order, then Unsorted last while any channel is not in a folder. */
@Composable
private fun FolderChips(data: HomeData, onTab: (HomeTab) -> Unit) {
  val colors = plainTubeColors
  LazyRow(
    Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp).semantics { contentDescription = "Filter by folder" },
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

/** The top of the Unsorted tab: how many channels wait for a folder, and the way to sort them. */
@Composable
private fun UnsortedHeader(count: Int, onSort: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      "${plural(count, "channel")} not in a folder",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      modifier = Modifier.weight(1f),
    )
    Key("Sort", onClick = onSort, style = KeyStyle.Primary, size = KeySize.Small)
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
private fun EmptyFeed(data: HomeData, onSort: () -> Unit) {
  when {
    data.tab == HomeTab.All && data.sorted == 0 && data.unsorted > 0 ->
      EmptyNote(
        title = "Nothing sorted yet",
        body = "Sort channels into folders to see their videos here.",
        content = { Key("Sort channels", onClick = onSort, style = KeyStyle.Primary) },
      )
    data.tab is HomeTab.Folder ->
      EmptyNote(title = "Nothing here yet", body = "This folder has no creators. Add some from Folders.")
    else ->
      EmptyNote(
        title = "Nothing here yet",
        body = "New uploads arrive from your creators' public feeds when you are online. Pull down to check now.",
      )
  }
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
