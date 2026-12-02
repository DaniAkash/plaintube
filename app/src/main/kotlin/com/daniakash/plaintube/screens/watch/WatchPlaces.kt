package com.daniakash.plaintube.screens.watch

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.playback.WatchTab

/** One list under the player. The channel's tab is another list once another channel's video plays. */
data class ListKey(val tab: WatchTab, val creatorId: String?)

fun listKey(tab: WatchTab, creatorId: String?) = ListKey(tab, creatorId.takeIf { tab == WatchTab.Channel })

/** How far a list was scrolled when it was left. */
data class ListPlace(val item: Int, val offset: Int)

/**
 * What one opening of the watch view remembers, also while the player is docked: where it is scrolled to, where each
 * list was left and what it showed, and the video whose lists the tabs show. [queued] holds the queue's videos read so
 * far, by ID, and [allEarlier] whether the folded earlier ones are shown. [seenAtTabs] is the last request to bring the
 * tabs up that was followed.
 */
data class WatchMemory(
  val list: LazyListState = LazyListState(),
  val places: MutableMap<ListKey, ListPlace> = mutableMapOf(),
  val rows: SnapshotStateMap<ListKey, List<FeedRow>> = mutableStateMapOf(),
  val queued: SnapshotStateMap<String, FeedRow> = mutableStateMapOf(),
  val allEarlier: MutableState<Boolean> = mutableStateOf(false),
  val shown: MutableState<FeedRow?> = mutableStateOf(null),
  val seenAtTabs: MutableIntState = mutableIntStateOf(0),
)

/**
 * Leaves the list [from] for [to], which comes back where it was left. While the tabs are under the player they stay
 * there; above that, nothing moves.
 */
fun WatchMemory.switchList(from: ListKey, to: ListKey) {
  val stuck = list.firstVisibleItemIndex >= TABS_ITEM
  if (stuck) places[from] = ListPlace(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
  else places.remove(from)
  val place = places[to] ?: ListPlace(TABS_ITEM, 0).takeIf { stuck } ?: return
  list.requestScrollToItem(place.item, place.offset)
}
