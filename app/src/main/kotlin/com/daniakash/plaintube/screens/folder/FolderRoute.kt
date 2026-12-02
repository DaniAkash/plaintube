package com.daniakash.plaintube.screens.folder

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.daniakash.plaintube.app.FolderDetail
import com.daniakash.plaintube.app.Folders
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.ScreenTopBar
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.components.folder.rememberOpenEditFolder
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayKind
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.shuffled
import com.daniakash.plaintube.ui.icons.LucidePencil

@Composable
fun FolderRoute(route: FolderDetail, nav: Navigator, now: () -> Long = System::currentTimeMillis) {
  val data = rememberFolderData(route.id) ?: return
  val folder = data.folder
  var sort by rememberSaveable { mutableStateOf(FolderSort.Newest) }
  var filter by rememberSaveable { mutableStateOf<String?>(null) }
  val play = LocalPlayQueue.current
  if (folder == null) {
    ScreenTopBar(route, title = "Folder")
    return
  }
  val edit = rememberOpenEditFolder(folder, onDeleted = { nav.setRoot(Folders) })
  ScreenTopBar(route, folder.name) { PlainIconButton(LucidePencil, "Edit folder", edit, bare = true) }
  val shown = folderVideos(data.videos, sort, filter?.takeIf { id -> data.creators.any { it.id == id } })
  val ids = shown.map { it.id }
  FolderScreen(
    FolderView(folder, data.creators, data.videos, shown, sort, filter, remember { now() }),
    FolderActions(
      onPlayAll = { play(PlayRequest(ids, label = folder.name, folderId = folder.id, kind = PlayKind.All)) },
      onShuffle = {
        play(
          PlayRequest(
            shuffled(ids),
            label = "${folder.name}, shuffled",
            folderId = folder.id,
            kind = PlayKind.Shuffled,
          ),
        )
      },
      onPlay = { video -> play(PlayRequest(listOf(video.id), folderId = folder.id)) },
      onFilter = { id -> filter = if (filter == id) null else id },
      onSort = { sort = it },
      onEdit = edit,
    ),
  )
}
