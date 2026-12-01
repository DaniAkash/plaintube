package com.daniakash.plaintube.screens.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.ftsMatch
import com.daniakash.plaintube.screens.library.foldersByCreator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest

/** How many videos a search lists. */
const val VIDEO_RESULTS = 20

private const val TYPING_PAUSE_MS = 250L

/** What matched [query]: folders and followed creators by name, videos by the words in their titles. */
data class SearchResults(
  val query: String = "",
  val folders: List<FolderSummary> = emptyList(),
  val creators: List<CreatorEntity> = emptyList(),
  val creatorFolders: Map<String, List<String>> = emptyMap(),
  val videos: List<FeedRow> = emptyList(),
) {
  val isEmpty: Boolean
    get() = folders.isEmpty() && creators.isEmpty() && videos.isEmpty()
}

/** Searches the library only: nothing here ever reaches YouTube. */
suspend fun PlainTubeDatabase.searchLibrary(query: String): SearchResults {
  val text = query.trim()
  if (text.isEmpty()) return SearchResults()
  val folders = folders().observeSummaries().first().filter { it.folder.name.contains(text, ignoreCase = true) }
  val creators = creators().findByName(text).filter { it.followed }
  val match = ftsMatch(text)
  val videos = if (match.isEmpty()) emptyList() else feed().search(match, VIDEO_RESULTS)
  val filed = if (creators.isEmpty()) emptyMap() else foldersByCreator(library().observeCreatorFolders().first())
  return SearchResults(text, folders, creators, filed, videos)
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@Composable
fun rememberSearchResults(query: String): SearchResults {
  val db = appGraph.library
  val current by rememberUpdatedState(query)
  val results by
    remember(db) {
        snapshotFlow { current.trim() }
          .distinctUntilChanged()
          .debounce(TYPING_PAUSE_MS)
          .mapLatest { db.searchLibrary(it) }
      }
      .collectAsStateWithLifecycle(SearchResults())
  return results
}
