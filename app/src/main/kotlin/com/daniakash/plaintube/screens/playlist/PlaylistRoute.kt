package com.daniakash.plaintube.screens.playlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.daniakash.plaintube.app.PlaylistDetail
import com.daniakash.plaintube.app.ScreenTopBar
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.shuffled

@Composable
fun PlaylistRoute(route: PlaylistDetail, now: () -> Long = System::currentTimeMillis) {
  val data = rememberPlaylistData(route.id) ?: return
  val play = LocalPlayQueue.current
  val summary = data.summary
  ScreenTopBar(route, summary?.playlist?.name ?: "Playlist")
  if (summary == null) return
  val name = summary.playlist.name
  val ids = data.rows.map { it.video.id }
  PlaylistScreen(
    summary,
    data.rows,
    remember { now() },
    PlaylistActions(
      onPlayAll = { play(PlayRequest(ids, label = name)) },
      onShuffle = { play(PlayRequest(shuffled(ids), label = "$name, shuffled")) },
      onPlayAt = { index -> play(PlayRequest(ids, startIndex = index, label = name)) },
    ),
  )
}
