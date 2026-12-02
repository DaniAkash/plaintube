package com.daniakash.plaintube.screens.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Videos are read in steps of this many, and this many are kept ready below the last one in view. */
private const val STEP = 60
private const val AHEAD = 30

private const val CONTINUE_ROW = 4

/** How far an item may move before the list no longer follows it by its key, with room to spare. */
private const val FOLLOWED_MOVE = 50

private fun PlainTubeDatabase.newest(tab: HomeTab, limit: Int): Flow<FeedCards> =
  when (tab) {
    HomeTab.All -> homeFeed().sorted(limit)
    is HomeTab.Folder -> homeFeed().inFolder(tab.id, limit)
    HomeTab.Unsorted -> homeFeed().unsorted(limit)
  }.map { rows -> FeedCards(rows.map { it.toCard() }, complete = rows.size < limit) }

/** The started videos the tab [tab] offers to carry on with, the last watched first. */
private fun PlainTubeDatabase.continueWatching(tab: HomeTab): Flow<List<FeedRow>> =
  when (tab) {
    HomeTab.All -> homeFeed().continueSorted(CONTINUE_ROW)
    is HomeTab.Folder -> homeFeed().continueInFolder(tab.id, CONTINUE_ROW)
    HomeTab.Unsorted -> homeFeed().continueUnsorted(CONTINUE_ROW)
  }

/** [count] rounded up to whole steps. */
private fun stepsFor(count: Int): Int = (count + STEP - 1) / STEP * STEP

/** The feed of the tab on screen: its videos, null before the first read, and the list that shows them. */
data class TabFeed(val videos: FeedCards?, val pickUp: List<FeedCard>, val list: LazyListState, val fresh: Int)

/** What is on screen of a tab, as the functions below share it. */
private data class OpenTab(
  val tab: HomeTab,
  val memories: TabMemories,
  val videos: MutableState<FeedCards?>,
  val limit: MutableIntState,
  val list: LazyListState,
)

private fun openTab(db: PlainTubeDatabase, tab: HomeTab): OpenTab {
  val memories = tabMemories(db)
  val kept = memories[tab] ?: TabMemory()
  val at = kept.place.videoId?.let { id -> kept.feed?.let { placeIn(it, it.cards, id) } }
  return OpenTab(
    tab,
    memories,
    mutableStateOf(kept.feed),
    mutableIntStateOf(stepsFor((at ?: 0) + AHEAD)),
    if (at == null) LazyListState() else LazyListState(itemsAboveVideos(tab, kept.pickUp) + at, -kept.place.offset),
  )
}

/**
 * Shows [next], keeping the video being read where it is. When [next] does not reach it, as after many new uploads,
 * more is read first and what is on screen stays.
 */
private fun OpenTab.show(next: FeedCards, itemsAbove: Int) {
  val place = list.place() ?: memories[tab]?.place ?: TopOfFeed
  val before = videos.value?.cards.orEmpty()
  val at = place.videoId?.let { placeIn(next, before, it) }
  val reachesPlace = place.videoId == null || next.complete || (at != null && next.cards.size >= at + AHEAD)
  if (!reachesPlace) {
    limit.intValue = if (at == null) limit.intValue * 2 else stepsFor(at + AHEAD)
    return
  }
  if (at != null) {
    val was = before.indexOfFirst { it.id == place.videoId }
    val sameVideo = next.cards[at].id == place.videoId
    if (at != was && !follows(place, sameVideo, at - was)) list.requestScrollToItem(itemsAbove + at, -place.offset)
  }
  videos.value = next
  memories.change(tab) { copy(feed = next) }
}

/**
 * Whether the list is left to itself when the video at [place] moves by [by] items. It follows the first item in view
 * by its key over short moves; with a heading in view it would follow the heading, but asking for the place would stop
 * a scroll that is going on.
 */
private fun OpenTab.follows(place: FeedPlace, sameVideo: Boolean, by: Int): Boolean =
  if (place.offset > 0) list.isScrollInProgress else sameVideo && abs(by) <= FOLLOWED_MOVE

/** Reads the tab's newest videos and shows every change, reading further down as the list gets near the end. */
@OptIn(ExperimentalCoroutinesApi::class)
private suspend fun OpenTab.follow(db: PlainTubeDatabase, pickUp: State<List<FeedCard>>) = coroutineScope {
  launch { snapshotFlow { list.place() }.filterNotNull().collect { memories.change(tab) { copy(place = it) } } }
  launch {
    snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
      .collect { last -> limit.intValue = maxOf(limit.intValue, stepsFor(last + AHEAD)) }
  }
  snapshotFlow { limit.intValue }
    .flatMapLatest { db.newest(tab, it).distinctUntilChanged().flowOn(Dispatchers.Default) }
    .collect { show(it, itemsAboveVideos(tab, pickUp.value)) }
}

/**
 * The feed of [tab] at the place it was left. Only this tab reads the database, and only as far down as its list has
 * been; every other tab is just remembered, and catches up when it is chosen again.
 */
@Composable
internal fun rememberTabFeed(db: PlainTubeDatabase, tab: HomeTab): TabFeed =
  key(db, tab) {
    val open = remember { openTab(db, tab) }
    val pickUp = remember {
      db
        .continueWatching(tab)
        .map { rows -> rows.map { it.toCard() } }
        .distinctUntilChanged()
        .onEach { cards -> open.memories.change(tab) { copy(pickUp = cards) } }
    }
      .collectAsStateWithLifecycle(open.memories[tab]?.pickUp.orEmpty())
    val lifecycle = LocalLifecycleOwner.current
    // The list, the database and the scroll position change on their own, with no event handler to do this in.
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { open.follow(db, pickUp) } }
    TabFeed(open.videos.value, pickUp.value, open.list, rememberNewSinceTop(open))
  }

/**
 * How many videos arrived above the newest one the reader last had at the top of the feed, while they were scrolled
 * down or on another tab. Zero while the list is at the top, where new videos simply appear.
 */
@Composable
private fun rememberNewSinceTop(open: OpenTab): Int {
  val cards = open.videos.value?.cards.orEmpty()
  val newest = cards.firstOrNull()?.id
  var seenNewest by remember { mutableStateOf(open.memories[open.tab]?.newestSeen) }
  val atTop by remember { derivedStateOf { open.list.firstVisibleItemIndex == 0 } }
  // The newest card depends on the database and the scroll position on the reader, neither of which has an event
  // handler here; this keeps the newest card seen at the top in step with both.
  LaunchedEffect(atTop, newest) {
    if (atTop || seenNewest == null) {
      seenNewest = newest
      open.memories.change(open.tab) { copy(newestSeen = newest) }
    }
  }
  return if (atTop) 0 else cards.indexOfFirst { it.id == seenNewest }.coerceAtLeast(0)
}
