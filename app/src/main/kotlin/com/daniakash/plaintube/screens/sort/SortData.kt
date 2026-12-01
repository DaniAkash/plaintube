package com.daniakash.plaintube.screens.sort

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.db.VideoEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Everything the sort deck draws: who is left, where they can go, and the top creator's recent videos. */
data class SortData(
  val unsorted: List<CreatorEntity>,
  val folders: List<FolderSummary>,
  val followed: Int,
  val topVideos: List<VideoEntity>,
)

/** The deck in order: unsorted creators, minus the ones skipped this session. */
fun sortQueue(unsorted: List<CreatorEntity>, skipped: Set<String>): List<CreatorEntity> = unsorted.filter {
  it.id !in skipped
}

@Composable
fun rememberSortData(skipped: Set<String>): SortData? {
  val db = appGraph.library
  val unsortedState = remember(db) { db.creators().observeUnsorted() }.collectAsStateWithLifecycle(null)
  val foldersState = remember(db) { db.folders().observeSummaries() }.collectAsStateWithLifecycle(null)
  val unsorted = unsortedState.value
  val folders = foldersState.value
  val followed by remember(db) { db.creators().observeFollowedCount() }.collectAsStateWithLifecycle(0)
  val topId = unsorted?.let { sortQueue(it, skipped).firstOrNull()?.id }
  val videos: Flow<List<VideoEntity>> =
    remember(db, topId) { topId?.let { db.videos().observeByCreator(it) } ?: flowOf(emptyList()) }
  val topVideos by videos.collectAsStateWithLifecycle(emptyList())
  if (unsorted == null || folders == null) return null
  return SortData(unsorted, folders, followed, topVideos)
}
