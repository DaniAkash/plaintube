package com.daniakash.plaintube.screens.watch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.playback.PlayQueue
import kotlinx.coroutines.flow.flowOf

private const val MORE_LIMIT = 13

/** One row in the list under the player; [queueIndex] is set for videos in the queue. */
data class MoreRow(val row: FeedRow, val queueIndex: Int? = null)

/** The list under the player: what plays next, or more from the folder or creator. */
data class MoreList(val title: String, val note: String, val rows: List<MoreRow>, val folder: FolderSummary? = null)

/** What the watch view shows for the current video. */
data class WatchData(
  val current: FeedRow?,
  val folderNames: List<String>,
  val more: MoreList,
  val inWatchLater: Boolean = false,
)

private const val BROWSE_NOTE = "Newest first. Nothing plays next unless you queue it."

/** The queue in order when there is one; otherwise more from the folder it came from, or from its creator. */
fun moreList(
  queue: PlayQueue,
  queueRows: List<FeedRow>,
  folder: FolderSummary?,
  folderRows: List<FeedRow>,
  creatorName: String?,
  creatorRows: List<FeedRow>,
): MoreList {
  if (queue.isQueue) {
    val byId = queueRows.associateBy { it.video.id }
    val note =
      if (queue.label == "your queue" || queue.label.isEmpty())
        "You queued these. Each starts while the player is on screen."
      else "Plays in this order while the player is on screen."
    return MoreList(
      title = "Next in ${queue.label.ifEmpty { "your queue" }}",
      note = note,
      rows = queue.ids.mapIndexedNotNull { i, id -> byId[id]?.let { MoreRow(it, i) } },
    )
  }
  val others = { rows: List<FeedRow> ->
    rows.filter { it.video.id != queue.current }.take(MORE_LIMIT - 1).map(::MoreRow)
  }
  return when {
    folder != null -> MoreList("More in ${folder.folder.name}", BROWSE_NOTE, others(folderRows), folder)
    creatorName != null -> MoreList("More from $creatorName", BROWSE_NOTE, others(creatorRows))
    else -> MoreList("More", BROWSE_NOTE, emptyList())
  }
}

@Composable
fun rememberWatchData(queue: PlayQueue): WatchData {
  val db = appGraph.library
  val id = queue.current
  val current by remember(db, id) { db.feed().observeRow(id) }.collectAsStateWithLifecycle(null)
  val creatorId = current?.video?.creatorId
  val folders by remember(db) { db.folders().observeSummaries() }.collectAsStateWithLifecycle(emptyList())
  val memberOf by
    remember(db, creatorId) { creatorId?.let { db.creators().observeFolderIds(it) } ?: flowOf(emptyList()) }
      .collectAsStateWithLifecycle(emptyList())
  val folder = folders.firstOrNull { it.folder.id == (queue.folderId ?: memberOf.firstOrNull()) }
  val queueRows by
    remember(db, queue.ids) { if (queue.isQueue) db.feed().observeRows(queue.ids) else flowOf(emptyList()) }
      .collectAsStateWithLifecycle(emptyList())
  val folderRows by
    remember(db, folder?.folder?.id, queue.isQueue) {
        folder?.takeUnless { queue.isQueue }?.let { db.feed().observeInFolder(it.folder.id, MORE_LIMIT) }
          ?: flowOf(emptyList())
      }
      .collectAsStateWithLifecycle(emptyList())
  val creatorRows by
    remember(db, creatorId, queue.isQueue) {
        creatorId?.takeUnless { queue.isQueue }?.let { db.feed().observeByCreator(it, MORE_LIMIT) }
          ?: flowOf(emptyList())
      }
      .collectAsStateWithLifecycle(emptyList())
  val inWatchLater by remember(db, id) { db.playlists().observeInWatchLater(id) }.collectAsStateWithLifecycle(false)
  val names = folders.filter { it.folder.id in memberOf }.map { it.folder.name }
  val more = moreList(queue, queueRows, folder, folderRows, current?.creatorName, creatorRows)
  return WatchData(current, names, more, inWatchLater)
}
