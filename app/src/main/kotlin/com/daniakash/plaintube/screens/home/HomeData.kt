package com.daniakash.plaintube.screens.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.map
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.folderSummaries
import com.daniakash.plaintube.modules.feeds.ChannelGroup
import com.daniakash.plaintube.modules.feeds.FeedStatus
import java.util.WeakHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val PAGE = 30
private const val CONTINUE_ROW = 4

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
 * Everything Home shows: the tab, folder tabs, how many channels are unsorted and how many sit in folders, videos to
 * pick up again from that tab, the feed and refresh status.
 */
data class HomeData(
  val tab: HomeTab,
  val folders: List<FolderSummary>,
  val unsorted: Int,
  val sorted: Int,
  val pickUp: List<FeedCard>,
  val feed: LazyPagingItems<FeedCard>,
  val status: FeedStatus,
)

/**
 * Home's feed pages for one tab at a time, loaded and kept outside composition. Coming back to Home, or Home being
 * drawn again for any reason, shows the pages already loaded instead of starting from an empty list.
 */
fun homePages(scope: CoroutineScope, db: PlainTubeDatabase): (HomeTab) -> Flow<PagingData<FeedCard>> {
  var current: Pair<HomeTab, Flow<PagingData<FeedCard>>>? = null
  var pagesScope: CoroutineScope? = null
  return { tab ->
    current?.takeIf { it.first == tab }?.second
      ?: run {
        pagesScope?.cancel()
        val next = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
        pagesScope = next
        Pager(PagingConfig(pageSize = PAGE, enablePlaceholders = false)) {
            when (tab) {
              HomeTab.All -> db.homeFeed().sorted()
              is HomeTab.Folder -> db.homeFeed().inFolder(tab.id)
              HomeTab.Unsorted -> db.homeFeed().unsorted()
            }
          }
          .flow
          .map { pages -> pages.map { it.toCard() } }
          .cachedIn(next)
          .also { current = tab to it }
      }
  }
}

private val pagesByLibrary = WeakHashMap<PlainTubeDatabase, (HomeTab) -> Flow<PagingData<FeedCard>>>()

/** The one set of Home pages for [db], made on first use. */
private fun sharedHomePages(db: PlainTubeDatabase): (HomeTab) -> Flow<PagingData<FeedCard>> =
  synchronized(pagesByLibrary) {
    pagesByLibrary.getOrPut(db) { homePages(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), db) }
  }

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

/** The started videos the tab [tab] offers to carry on with, the last watched first. */
private fun PlainTubeDatabase.continueWatching(tab: HomeTab): Flow<List<FeedRow>> =
  when (tab) {
    HomeTab.All -> homeFeed().continueSorted(CONTINUE_ROW)
    is HomeTab.Folder -> homeFeed().continueInFolder(tab.id, CONTINUE_ROW)
    HomeTab.Unsorted -> homeFeed().continueUnsorted(CONTINUE_ROW)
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
  val pickUp by
    remember(db, tab) { db.continueWatching(tab).map { rows -> rows.map { it.toCard() } }.distinctUntilChanged() }
      .collectAsStateWithLifecycle(emptyList())
  val feed = remember(db, tab) { sharedHomePages(db)(tab) }.collectAsLazyPagingItems()
  val sorted = folders.sumOf { it.creatorCount }
  return HomeData(tab, folders, unsorted ?: 0, sorted, pickUp, feed, graph.feeds.status.value)
}
