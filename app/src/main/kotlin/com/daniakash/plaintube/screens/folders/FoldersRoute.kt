package com.daniakash.plaintube.screens.folders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.FolderDetail
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.SortCreators
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.folder.rememberOpenNewFolder
import com.daniakash.plaintube.components.scenes.FOLDER_MODEL_THUMBS
import com.daniakash.plaintube.modules.db.folderSummaries
import com.daniakash.plaintube.modules.db.reorderFolders
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayKind
import com.daniakash.plaintube.modules.playback.PlayRequest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun FoldersRoute(nav: Navigator) {
  val db = appGraph.library
  val scope = rememberCoroutineScope()
  val play = LocalPlayQueue.current
  val folders by remember(db) { db.folderSummaries() }.collectAsStateWithLifecycle(null)
  val unsorted by
    remember(db) { db.creators().observeUnsortedCount().distinctUntilChanged() }.collectAsStateWithLifecycle(0)
  var featured by rememberSaveable { mutableStateOf<Int?>(null) }
  val newFolder = rememberOpenNewFolder()
  val list = folders ?: return
  val index = featured ?: ((list.size - 1) / 2)
  FoldersScreen(
    list,
    index,
    unsorted,
    FoldersActions(
      onStep = { featured = (index + it).coerceIn(0, (list.size - 1).coerceAtLeast(0)) },
      onFeature = { featured = it },
      thumbnailsOf = { db.library().latestInFolder(it, FOLDER_MODEL_THUMBS) },
      onOpen = { nav.go(FolderDetail(it)) },
      onPlay = { id ->
        val name = list.firstOrNull { it.folder.id == id }?.folder?.name.orEmpty()
        scope.launch {
          play(PlayRequest(db.videos().idsInFolder(id), label = name, folderId = id, kind = PlayKind.All))
        }
      },
      onSort = { nav.go(SortCreators) },
      onNewFolder = newFolder,
      onReorder = { ids -> scope.launch { db.reorderFolders(ids) } },
    ),
  )
}
