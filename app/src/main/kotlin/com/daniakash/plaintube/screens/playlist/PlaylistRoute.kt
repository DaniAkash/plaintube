package com.daniakash.plaintube.screens.playlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.PlaylistDetail
import com.daniakash.plaintube.app.PlaylistEdit
import com.daniakash.plaintube.app.ScreenTopBar
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.components.video.HandoffList
import com.daniakash.plaintube.components.video.LocalHandoffList
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayKind
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.shuffled
import com.daniakash.plaintube.ui.icons.LucidePencil

@Composable
fun PlaylistRoute(route: PlaylistDetail, nav: Navigator, now: () -> Long = System::currentTimeMillis) {
  val data = rememberPlaylistData(route.id) ?: return
  val play = LocalPlayQueue.current
  val handoff = LocalHandoffList.current
  val summary = data.summary
  val edit = { nav.go(PlaylistEdit(route.id)) }
  ScreenTopBar(route, summary?.playlist?.name ?: "Playlist") {
    if (summary != null) PlainIconButton(LucidePencil, "Edit playlist", edit, bare = true)
  }
  if (summary == null) return
  val ids = data.rows.map { it.video.id }
  PlaylistScreen(
    summary,
    data.rows,
    remember { now() },
    PlaylistActions(
      onPlayAll = { play(PlayRequest(ids, kind = PlayKind.All)) },
      onShuffle = { play(PlayRequest(shuffled(ids), kind = PlayKind.Shuffled)) },
      onPlayAt = { index -> play(PlayRequest(ids, startIndex = index)) },
      onEdit = edit,
      onYouTube = { handoff(HandoffList("Open ${summary.playlist.name} in YouTube", ids)) },
    ),
  )
}
