package com.daniakash.plaintube.screens.playlists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.playlist.COVER_SLOTS
import com.daniakash.plaintube.components.playlist.coversById
import com.daniakash.plaintube.components.playlist.shownPlaylists
import com.daniakash.plaintube.modules.db.PlaylistSummary

/** The playlists to show, Watch later first, with the first videos of each for its cover. */
data class PlaylistsData(val playlists: List<PlaylistSummary>, val covers: Map<String, List<String>>)

@Composable
fun rememberPlaylistsData(): PlaylistsData? {
  val db = appGraph.library
  val all by remember(db) { db.playlists().observeSummaries() }.collectAsStateWithLifecycle(null)
  val links by remember(db) { db.playlists().observeCovers(COVER_SLOTS) }.collectAsStateWithLifecycle(emptyList())
  val list = all ?: return null
  return PlaylistsData(shownPlaylists(list), coversById(links))
}
