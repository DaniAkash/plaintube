package com.daniakash.plaintube.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.feedback.EmptyNote
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.motion.LocalScrollTip
import com.daniakash.plaintube.ui.motion.RevealOnce
import com.daniakash.plaintube.ui.motion.rememberScrollTip
import com.daniakash.plaintube.ui.theme.plainTubeColors
import java.util.Collections
import kotlinx.coroutines.launch

/**
 * Newest uploads from followed creators, nothing else: tabs to narrow it, a nudge to sort, videos to pick up again, and
 * the whole feed by upload date. The tabs stay on screen while the feed scrolls. Pull down to check for new videos now;
 * a status over the top of the feed says how that is going. A card about the app itself goes in [content], above the
 * feed and in the item that is always there, so the list keeps its place by the same count of items with it or without.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  data: HomeData,
  now: Long,
  actions: HomeActions,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit = {},
) {
  val tip = rememberScrollTip()
  val list = data.feed.list
  val tabs = rememberTabsRow(data)
  val scope = rememberCoroutineScope()
  var asked by remember { mutableIntStateOf(0) }
  val toTop: () -> Unit = { scope.launch { list.animateScrollToItem(0) } }
  CompositionLocalProvider(LocalScrollTip provides tip.tilt) {
    Column(modifier.fillMaxSize()) {
      FolderChips(data, tabs, onTab = { if (it == data.tab) toTop() else actions.onTab(it) })
      PullToRefreshBox(
        isRefreshing = false,
        onRefresh = {
          asked++
          actions.onRefresh()
        },
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) {
        LazyColumn(
          Modifier.fillMaxSize().nestedScroll(tip.connection),
          state = list,
          contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 28.dp),
        ) {
          // An item that is always there keeps a list at its top there when a row appears above the feed.
          item(key = "top") {
            Column {
              Spacer(Modifier.height(6.dp))
              content()
            }
          }
          if (data.tab == HomeTab.Unsorted) item(key = "unsorted") { UnsortedHeader(data.unsorted, actions.onSort) }
          pickUp(data.feed.pickUp, now, actions)
          item(key = "newest") { Section("Newest first") }
          feed(data, now, actions)
          if (data.feed.videos?.complete == true) item(key = "end") { EndOfFeed() }
        }
        RefreshStatusLine(data.status, now, asked)
        if (data.feed.fresh > 0) {
          NewVideosPill(
            data.feed.fresh,
            onClick = toTop,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 28.dp),
          )
        }
      }
    }
  }
}

private fun LazyListScope.pickUp(cards: List<FeedCard>, now: Long, actions: HomeActions) {
  if (cards.isEmpty()) return
  item(key = "pickup") {
    Column {
      Section("Continue watching")
      LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
        items(cards, key = { it.id }) { card ->
          SmallVideoCard(card, now, onPlay = { actions.onPlay(card) }, modifier = Modifier.width(190.dp))
        }
      }
    }
  }
}

private fun LazyListScope.feed(data: HomeData, now: Long, actions: HomeActions) {
  val cards = data.feed.videos?.cards ?: return
  if (cards.isEmpty()) item(key = "empty") { EmptyFeed(data, actions.onSort) }
  items(cards, key = { it.id }, contentType = { VIDEO_ITEM }) { card ->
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

/** The top of the Unsorted tab: how many channels wait for a folder, and the way to sort them. */
@Composable
private fun UnsortedHeader(count: Int, onSort: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp),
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
      EmptyNote(title = "No videos yet", body = "No channels in this folder. Add some from Folders.")
    else ->
      EmptyNote(
        title = "No videos yet",
        body = "Pull down to check for new videos.",
      )
  }
}

@Composable
private fun EndOfFeed() {
  Column(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      "That's everything.",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      textAlign = TextAlign.Center,
    )
  }
}
