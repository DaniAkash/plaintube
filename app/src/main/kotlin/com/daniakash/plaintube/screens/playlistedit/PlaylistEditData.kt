package com.daniakash.plaintube.screens.playlistedit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.db.PlaylistEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest

/** How many library videos the builder offers at once. */
const val RESULT_LIMIT = 30

private const val TYPING_PAUSE_MS = 200L

/** What the builder filters the library by: words and a folder. */
data class LibraryFilter(val text: String = "", val folderId: Long? = null)

/** The playlist being built, what is in it, and the library videos that match the filter. */
data class PlaylistEditData(
  val playlist: PlaylistEntity?,
  val items: List<FeedRow>,
  val folders: List<FolderSummary>,
  val results: List<FeedRow>,
)

/** What the builder can ask for. */
data class PlaylistEditActions(
  val onRename: (String) -> Unit,
  val onMove: (Int, Int) -> Unit,
  val onToggle: (String) -> Unit,
  val onPlay: () -> Unit,
  val onFilter: (LibraryFilter) -> Unit,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@Composable
fun rememberPlaylistEditData(id: String, filter: LibraryFilter): PlaylistEditData? {
  val db = appGraph.library
  val playlists by remember(db) { db.playlists().observeSummaries() }.collectAsStateWithLifecycle(null)
  val items by remember(db, id) { db.feed().observePlaylist(id) }.collectAsStateWithLifecycle(null)
  val folders by remember(db) { db.folders().observeSummaries() }.collectAsStateWithLifecycle(emptyList())
  val current by rememberUpdatedState(filter)
  val results by
    remember(db) {
        snapshotFlow { current }
          .debounce(TYPING_PAUSE_MS)
          .flatMapLatest { f -> db.feed().observeLibrary(f.folderId, f.text.trim(), RESULT_LIMIT) }
      }
      .collectAsStateWithLifecycle(emptyList())
  val list = playlists
  val inside = items
  if (list == null || inside == null) return null
  return PlaylistEditData(list.firstOrNull { it.playlist.id == id }?.playlist, inside, folders, results)
}
