package com.daniakash.plaintube.screens.playlists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.PlaylistDetail
import com.daniakash.plaintube.app.PlaylistEdit
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.feedback.LocalSnackbars
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.db.newPlaylistName
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayKind
import com.daniakash.plaintube.modules.playback.PlayRequest
import kotlinx.coroutines.launch

@Composable
fun PlaylistsRoute(nav: Navigator) {
  val db = appGraph.library
  val scope = rememberCoroutineScope()
  val play = LocalPlayQueue.current
  val snackbars = LocalSnackbars.current
  val data = rememberPlaylistsData() ?: return
  var featured by rememberSaveable { mutableStateOf<Int?>(null) }
  val list = data.playlists
  val index = (featured ?: ((list.size - 1) / 2)).coerceIn(0, (list.size - 1).coerceAtLeast(0))
  PlaylistsScreen(
    data,
    index,
    PlaylistsActions(
      onStep = { featured = (index + it).coerceIn(0, (list.size - 1).coerceAtLeast(0)) },
      onFeature = { featured = it },
      onOpen = { nav.go(PlaylistDetail(it)) },
      onPlay = { summary ->
        if (summary.videoCount == 0) {
          snackbars.show("This playlist is empty", null)
        } else {
          scope.launch {
            play(
              PlayRequest(
                db.playlists().videoIds(summary.playlist.id),
                label = summary.playlist.name,
                kind = PlayKind.All,
              ),
            )
          }
        }
      },
      onNew = {
        scope.launch {
          val name = newPlaylistName(db.playlists().all())
          nav.go(PlaylistEdit(db.createPlaylist(name, System.currentTimeMillis(), named = false)))
        }
      },
    ),
  )
}
