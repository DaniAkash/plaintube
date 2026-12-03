package com.daniakash.plaintube.screens.playlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.PlaylistEntity
import com.daniakash.plaintube.modules.db.PlaylistSummary
import kotlinx.coroutines.flow.map

/** One playlist and its videos in order; [summary] is null once the playlist is gone. */
data class PlaylistData(val summary: PlaylistSummary?, val rows: List<FeedRow>)

/** What the Playlist screen can ask for. */
data class PlaylistActions(
  val onPlayAll: () -> Unit,
  val onShuffle: () -> Unit,
  val onPlayAt: (Int) -> Unit,
  val onEdit: () -> Unit,
  val onYouTube: () -> Unit,
)

@Composable
fun rememberPlaylistData(id: String): PlaylistData? {
  val db = appGraph.library
  val summary =
    remember(db, id) { db.playlists().observeSummaries().map { list -> list.firstOrNull { it.playlist.id == id } } }
      .collectAsStateWithLifecycle(Loading)
  val rows by remember(db, id) { db.feed().observePlaylist(id) }.collectAsStateWithLifecycle(null)
  val loaded = summary.value
  val videos = rows ?: return null
  return if (loaded === Loading) null else PlaylistData(loaded, videos)
}

private val Loading =
  PlaylistSummary(PlaylistEntity(id = "", name = "", source = "", position = 0), videoCount = 0, totalSec = null)
