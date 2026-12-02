package com.daniakash.plaintube.screens.creator

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.folderSummaries
import com.daniakash.plaintube.modules.feeds.looksGone
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What the Creator screen can ask for. */
data class CreatorActions(
  val onToggleFolder: (Long, Boolean) -> Unit,
  val onNewFolder: () -> Unit,
  val onPlay: (VideoEntity) -> Unit,
  val onRemove: () -> Unit,
  val onHide: () -> Unit,
  val onShow: () -> Unit,
)

/**
 * A creator, every folder (with which ones hold them) and their videos newest first. [gone] when YouTube has said for
 * days that the channel does not exist.
 */
data class CreatorData(
  val creator: CreatorEntity?,
  val folders: List<FolderSummary>,
  val memberOf: Set<Long>,
  val videos: List<VideoEntity>,
  val gone: Boolean = false,
)

@Composable
fun rememberCreatorData(id: String): CreatorData? {
  val db = appGraph.library
  val creatorState = remember(db, id) { db.creators().observe(id) }.collectAsStateWithLifecycle(Loading)
  val folders by remember(db) { db.folderSummaries() }.collectAsStateWithLifecycle(emptyList())
  val memberOf by remember(db, id) { db.creators().observeFolderIds(id) }.collectAsStateWithLifecycle(emptyList())
  val videos by
    remember(db, id) { db.videos().observeByCreator(id).distinctUntilChanged() }
      .collectAsStateWithLifecycle(emptyList())
  val gone by
    remember(db, id) { db.channelChecks().observe(id).map { it?.looksGone == true }.distinctUntilChanged() }
      .collectAsStateWithLifecycle(false)
  val creator = creatorState.value
  return if (creator === Loading) null else CreatorData(creator, folders, memberOf.toSet(), videos, gone = gone)
}

private val Loading = CreatorEntity(id = "", name = "", url = "", color = "", addedAt = 0, source = "")
