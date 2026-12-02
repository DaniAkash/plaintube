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

/** What Home can ask for. A null chip means every followed creator. */
data class HomeActions(
  val onChip: (Long?) -> Unit,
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

/** Everything Home shows: folder chips, the unsorted count, videos to pick up again, the feed and refresh status. */
data class HomeData(
  val folderId: Long?,
  val folders: List<FolderSummary>,
  val unsorted: Int,
  val pickUp: List<FeedCard>,
  val feed: LazyPagingItems<FeedCard>,
  val status: FeedStatus,
)

/**
 * Home's feed pages for one folder chip at a time, loaded and kept outside composition. Coming back to Home, or Home
 * being drawn again for any reason, shows the pages already loaded instead of starting from an empty list.
 */
fun homePages(scope: CoroutineScope, db: PlainTubeDatabase): (Long?) -> Flow<PagingData<FeedCard>> {
  var current: Pair<Long?, Flow<PagingData<FeedCard>>>? = null
  var pagesScope: CoroutineScope? = null
  return { folderId ->
    current?.takeIf { it.first == folderId }?.second
      ?: run {
        pagesScope?.cancel()
        val next = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
        pagesScope = next
        Pager(PagingConfig(pageSize = PAGE, enablePlaceholders = false)) {
            if (folderId == null) db.feed().all() else db.feed().inFolder(folderId)
          }
          .flow
          .map { pages -> pages.map { it.toCard() } }
          .cachedIn(next)
          .also { current = folderId to it }
      }
  }
}

private val pagesByLibrary = WeakHashMap<PlainTubeDatabase, (Long?) -> Flow<PagingData<FeedCard>>>()

/** The one set of Home pages for [db], made on first use. */
private fun sharedHomePages(db: PlainTubeDatabase): (Long?) -> Flow<PagingData<FeedCard>> =
  synchronized(pagesByLibrary) {
    pagesByLibrary.getOrPut(db) { homePages(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), db) }
  }

/** Home's data for the folder chip [chosen], or every followed creator when it is null or the folder is gone. */
@Composable
fun rememberHomeData(chosen: Long?): HomeData {
  val graph = appGraph
  val db = graph.library
  val folders by remember(db) { db.folderSummaries() }.collectAsStateWithLifecycle(emptyList())
  val unsorted by
    remember(db) { db.creators().observeUnsortedCount().distinctUntilChanged() }.collectAsStateWithLifecycle(0)
  val folderId = chosen?.takeIf { id -> folders.any { it.folder.id == id } }
  val pickUp by
    remember(db) {
        db.feed().observeContinue(CONTINUE_ROW).map { rows -> rows.map { it.toCard() } }.distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(emptyList())
  val feed = remember(db, folderId) { sharedHomePages(db)(folderId) }.collectAsLazyPagingItems()
  return HomeData(folderId, folders, unsorted, pickUp, feed, graph.feeds.status.value)
}
