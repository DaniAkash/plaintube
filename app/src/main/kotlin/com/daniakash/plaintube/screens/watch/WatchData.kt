package com.daniakash.plaintube.screens.watch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.folderSummaries
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.WatchOpening
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.modules.playback.shownTab
import com.daniakash.plaintube.modules.playback.watchTabs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

/**
 * Whose lists the tabs show: the video that plays, or an earlier one while its list is being read. [creatorId] and
 * [creatorName] are its channel, [held] when another channel's video plays by now.
 */
data class TabSource(val creatorId: String?, val creatorName: String, val held: Boolean)

/** What the watch view shows for the current video, and the tabs under it; [upNext] is the next video's title. */
data class WatchData(
  val current: FeedRow?,
  val folderNames: List<String>,
  val inWatchLater: Boolean,
  val upNext: String?,
  val folders: List<FolderSummary>,
  val source: TabSource,
  val tabs: List<WatchTab>,
  val tab: WatchTab,
  val onFollow: () -> Unit,
)

/**
 * Whether the tabs move on to a new video: not while a channel's or folder's list is open and the video is by another
 * channel, so the list being read stays put.
 */
fun tabsFollow(tab: WatchTab, shownCreator: String?, newCreator: String?): Boolean =
  tab == WatchTab.Queue || shownCreator == newCreator

@Composable
fun rememberWatchData(queue: PlayQueue, opening: WatchOpening, memory: WatchMemory): WatchData {
  val db = appGraph.library
  val current = rememberRow(db, queue.current)
  val shown = memory.shown
  FollowCurrent(current, shown, opening.tab)
  val source = shown.value ?: current
  val folders by remember(db) { db.folderSummaries() }.collectAsStateWithLifecycle(null)
  val filedIn by
    remember(db, source?.video?.id) {
        source?.video?.let { db.pins().observeFoldersHolding(it.id, it.creatorId) } ?: flowOf(null)
      }
      .collectAsStateWithLifecycle(null)
  val currentFolders by
    remember(db, queue.current, current?.video?.creatorId) {
        db.pins().observeFoldersHolding(queue.current, current?.video?.creatorId)
      }
      .collectAsStateWithLifecycle(emptyList())
  val inWatchLater by
    remember(db, queue.current) { db.playlists().observeInWatchLater(queue.current) }.collectAsStateWithLifecycle(false)
  val next = queue.ids.getOrNull(queue.index + 1)?.takeIf { queue.ended }
  val upNext = next?.let { rememberRow(db, it) }
  val all = folders.orEmpty()
  val tabs =
    watchTabs(
      queue.isQueue,
      opening.tab,
      filedIn?.let { ids -> all.map { it.folder.id }.filter { it in ids } },
      queue.folderId,
    )
  return WatchData(
    current,
    all.filter { it.folder.id in currentFolders }.map { it.folder.name },
    inWatchLater,
    upNext?.video?.title,
    all,
    TabSource(
      source?.video?.creatorId,
      source?.creatorName ?: UNKNOWN_CHANNEL,
      held = source != null && current != null && source.video.creatorId != current.video.creatorId,
    ),
    tabs,
    shownTab(opening.tab, tabs),
    onFollow = { shown.value = current },
  )
}

/** What stands in for a channel's name when the library does not know the channel. */
const val UNKNOWN_CHANNEL = "Unknown channel"

@Composable
private fun rememberRow(db: PlainTubeDatabase, id: String): FeedRow? {
  val row by remember(db, id) { db.feed().observeRow(id).distinctUntilChanged() }.collectAsStateWithLifecycle(null)
  return row?.takeIf { it.video.id == id }
}

/** Moves [shown] on to the video that plays, unless the list on screen is another channel's and being read. */
@Composable
private fun FollowCurrent(current: FeedRow?, shown: MutableState<FeedRow?>, tab: WatchTab) {
  val open by rememberUpdatedState(tab)
  // The next video starts by itself, with no event handler here, and its channel is only known once it is read.
  LaunchedEffect(current?.video?.id, shown) {
    val old = shown.value
    if (current != null && (old == null || tabsFollow(open, old.video.creatorId, current.video.creatorId))) {
      shown.value = current
    }
  }
}
