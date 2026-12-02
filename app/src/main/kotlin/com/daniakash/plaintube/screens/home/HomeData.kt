package com.daniakash.plaintube.screens.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.db.folderSummaries
import com.daniakash.plaintube.modules.feeds.ChannelGroup
import com.daniakash.plaintube.modules.feeds.FeedStatus
import kotlinx.coroutines.flow.distinctUntilChanged

/** Home's tabs: every sorted channel, one folder, or the channels not in any folder yet. */
sealed interface HomeTab {
  data object All : HomeTab

  data class Folder(val id: Long) : HomeTab

  data object Unsorted : HomeTab
}

/** The channels a pull to refresh on [tab] is about. */
fun channelGroupOf(tab: HomeTab): ChannelGroup =
  when (tab) {
    HomeTab.All -> ChannelGroup.Sorted
    is HomeTab.Folder -> ChannelGroup.InFolder(tab.id)
    HomeTab.Unsorted -> ChannelGroup.Unsorted
  }

private const val FOLDER_KEY = "folder:"

/** [tab] as a short string that can be saved: "all", "unsorted" or "folder:<id>". */
fun homeTabKey(tab: HomeTab): String =
  when (tab) {
    HomeTab.All -> "all"
    is HomeTab.Folder -> FOLDER_KEY + tab.id
    HomeTab.Unsorted -> "unsorted"
  }

/** The tab a saved [key] stands for; anything unknown is All. */
fun homeTabOf(key: String?): HomeTab =
  when {
    key == "unsorted" -> HomeTab.Unsorted
    key?.startsWith(FOLDER_KEY) == true ->
      key.removePrefix(FOLDER_KEY).toLongOrNull()?.let(HomeTab::Folder) ?: HomeTab.All
    else -> HomeTab.All
  }

/** What Home can ask for. */
data class HomeActions(
  val onTab: (HomeTab) -> Unit,
  val onPlay: (FeedCard) -> Unit,
  val onCreator: (String) -> Unit,
  val onSort: () -> Unit,
  val onRefresh: () -> Unit,
)

/**
 * What a Home card shows of a feed video. It leaves out when the row was fetched, so two cards are equal exactly when
 * they look the same and an unchanged card is skipped when the list updates.
 */
@Immutable
data class FeedCard(
  val id: String,
  val title: String,
  val publishedAt: Long?,
  val durationSec: Int?,
  val creatorId: String?,
  val creatorName: String?,
  val creatorColor: String?,
  val watched: Boolean,
  val positionSec: Int?,
)

fun FeedRow.toCard() =
  FeedCard(
    id = video.id,
    title = video.title,
    publishedAt = video.publishedAt,
    durationSec = video.durationSec,
    creatorId = video.creatorId,
    creatorName = creatorName,
    creatorColor = creatorColor,
    watched = watchedAt != null,
    positionSec = positionSec,
  )

/**
 * Everything Home shows: the tab, folder tabs, how many channels are unsorted and how many sit in folders, that tab's
 * feed and refresh status.
 */
data class HomeData(
  val tab: HomeTab,
  val folders: List<FolderSummary>,
  val unsorted: Int,
  val sorted: Int,
  val feed: TabFeed,
  val status: FeedStatus,
)

/**
 * The tab to show for [chosen]: All when the chosen folder is gone, or when nothing is unsorted any more. While the
 * folders or the unsorted count are still loading (null), the choice stands.
 */
fun shownTab(chosen: HomeTab, folders: List<FolderSummary>?, unsorted: Int?): HomeTab =
  when (chosen) {
    HomeTab.All -> chosen
    is HomeTab.Folder -> if (folders == null || folders.any { it.folder.id == chosen.id }) chosen else HomeTab.All
    HomeTab.Unsorted -> if (unsorted == null || unsorted > 0) chosen else HomeTab.All
  }

/** Home's data for the tab [chosen], falling back to All when that tab is gone. */
@Composable
fun rememberHomeData(chosen: HomeTab): HomeData {
  val graph = appGraph
  val db = graph.library
  val loaded by remember(db) { db.folderSummaries() }.collectAsStateWithLifecycle(null)
  val unsorted by
    remember(db) { db.creators().observeUnsortedCount().distinctUntilChanged() }.collectAsStateWithLifecycle(null)
  val folders = loaded.orEmpty()
  val tab = shownTab(chosen, loaded, unsorted)
  val sorted = folders.sumOf { it.creatorCount }
  return HomeData(tab, folders, unsorted ?: 0, sorted, rememberTabFeed(db, tab), graph.feeds.status.value)
}
