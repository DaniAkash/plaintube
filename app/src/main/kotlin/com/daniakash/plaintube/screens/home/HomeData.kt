package com.daniakash.plaintube.screens.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.feeds.FeedStatus

private const val PAGE = 30
private const val CONTINUE_ROW = 4

/** What Home can ask for. A null chip means every followed creator. */
data class HomeActions(
  val onChip: (Long?) -> Unit,
  val onPlay: (FeedRow) -> Unit,
  val onCreator: (String) -> Unit,
  val onSort: () -> Unit,
  val onRefresh: () -> Unit,
)

/** Everything Home shows: folder chips, the unsorted count, videos to pick up again, the feed and refresh status. */
data class HomeData(
  val folderId: Long?,
  val folders: List<FolderSummary>,
  val unsorted: Int,
  val pickUp: List<FeedRow>,
  val feed: LazyPagingItems<FeedRow>,
  val status: FeedStatus,
)

/** Home's data for the folder chip [chosen], or every followed creator when it is null or the folder is gone. */
@Composable
fun rememberHomeData(chosen: Long?): HomeData {
  val graph = appGraph
  val db = graph.library
  val folders by remember(db) { db.folders().observeSummaries() }.collectAsStateWithLifecycle(emptyList())
  val unsorted by remember(db) { db.creators().observeUnsortedCount() }.collectAsStateWithLifecycle(0)
  val folderId = chosen?.takeIf { id -> folders.any { it.folder.id == id } }
  val pickUp by remember(db) { db.feed().observeContinue(CONTINUE_ROW) }.collectAsStateWithLifecycle(emptyList())
  val feed =
    remember(db, folderId) {
        Pager(PagingConfig(pageSize = PAGE, enablePlaceholders = false)) {
            if (folderId == null) db.feed().all() else db.feed().inFolder(folderId)
          }
          .flow
      }
      .collectAsLazyPagingItems()
  return HomeData(folderId, folders, unsorted, pickUp, feed, graph.feeds.status.value)
}
