package com.daniakash.plaintube.screens.playlistedit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.daniakash.plaintube.app.PlaylistEdit
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.movePlaylistVideo
import com.daniakash.plaintube.modules.db.renamePlaylist
import com.daniakash.plaintube.modules.db.togglePlaylistVideo
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayKind
import com.daniakash.plaintube.modules.playback.PlayRequest
import kotlinx.coroutines.launch

@Composable
fun PlaylistEditRoute(route: PlaylistEdit, now: () -> Long = System::currentTimeMillis) {
  val db = appGraph.library
  val scope = rememberCoroutineScope()
  val play = LocalPlayQueue.current
  var text by rememberSaveable { mutableStateOf("") }
  var folderId by rememberSaveable { mutableStateOf<Long?>(null) }
  val filter = LibraryFilter(text, folderId)
  val data = rememberPlaylistEditData(route.id, filter) ?: return
  val playlist = data.playlist ?: return
  PlaylistEditScreen(
    playlist,
    data,
    filter,
    remember { now() },
    PlaylistEditActions(
      onRename = { name -> scope.launch { db.renamePlaylist(playlist.id, name) } },
      onMove = { index, delta -> scope.launch { db.movePlaylistVideo(playlist.id, index, delta) } },
      onToggle = { videoId -> scope.launch { db.togglePlaylistVideo(playlist.id, videoId) } },
      onPlay = { play(PlayRequest(data.items.map { it.video.id }, label = playlist.name, kind = PlayKind.All)) },
      onFilter = {
        text = it.text
        folderId = it.folderId
      },
    ),
  )
}
