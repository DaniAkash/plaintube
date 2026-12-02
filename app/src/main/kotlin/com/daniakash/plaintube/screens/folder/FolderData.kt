package com.daniakash.plaintube.screens.folder

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderEntity
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.folderSummaries
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** One folder with its creators and videos; [folder] is null once it is deleted. */
data class FolderData(val folder: FolderEntity?, val creators: List<CreatorEntity>, val videos: List<VideoEntity>)

@Composable
fun rememberFolderData(id: Long): FolderData? {
  val db = appGraph.library
  val folderState =
    remember(db, id) {
        db.folderSummaries().map { list -> list.firstOrNull { it.folder.id == id }?.folder }.distinctUntilChanged()
      }
      .collectAsStateWithLifecycle(Loading)
  val creators by remember(db, id) { db.folders().observeCreators(id) }.collectAsStateWithLifecycle(emptyList())
  val videos by
    remember(db, id) { db.folders().observeVideos(id).distinctUntilChanged() }.collectAsStateWithLifecycle(emptyList())
  val folder = folderState.value
  return if (folder === Loading) null else FolderData(folder, creators, videos)
}

private val Loading = FolderEntity(id = -1, name = "", color = "", position = 0, createdAt = 0)
