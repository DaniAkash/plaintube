package com.daniakash.plaintube.app

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.components.creator.hideChannel
import com.daniakash.plaintube.components.feedback.Snackbars
import com.daniakash.plaintube.components.player.PlayerController
import com.daniakash.plaintube.components.playlist.shownPlaylists
import com.daniakash.plaintube.components.sheets.Sheets
import com.daniakash.plaintube.components.video.AddToPlaylistSheet
import com.daniakash.plaintube.components.video.FolderPick
import com.daniakash.plaintube.components.video.HandoffList
import com.daniakash.plaintube.components.video.HandoffSheet
import com.daniakash.plaintube.components.video.PlaylistPick
import com.daniakash.plaintube.components.video.SaveToFolderSheet
import com.daniakash.plaintube.components.video.VideoMarks
import com.daniakash.plaintube.components.video.VideoMenuActions
import com.daniakash.plaintube.components.video.VideoMenuSheet
import com.daniakash.plaintube.modules.db.FolderVideoEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.addToPlaylist
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.db.removeFromPlaylist
import com.daniakash.plaintube.modules.db.toggleWatchLater
import com.daniakash.plaintube.modules.handoff.openInYouTube
import com.daniakash.plaintube.modules.handoff.youTubeUrl
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.recordWatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

internal const val CANNOT_OPEN = "This video can't be opened in YouTube"

/** What any screen can do with a video beyond playing it: its menu, and handing it to the YouTube app. */
data class VideoActions(
  val openMenu: (String) -> Unit,
  val saveToFolder: (String) -> Unit,
  val addToPlaylist: (String) -> Unit,
  val toggleWatchLater: (String) -> Unit,
  val handoff: (PlayRequest, Boolean) -> Unit,
  val handoffList: (HandoffList) -> Unit,
)

/** Everything the video sheets need from the shell. */
internal data class SheetDeps(
  val library: PlainTubeDatabase,
  val controller: PlayerController,
  val queue: QueueActions,
  val sheets: Sheets,
  val navigator: Navigator,
  val snackbars: Snackbars,
  val scope: CoroutineScope,
  val play: (PlayRequest) -> Unit,
  val settings: DataStore<Preferences>,
  val nextParts: MutableMap<Int, Int>,
  val openInApp: (List<String>) -> Unit,
)

/** Saves a video to Watch later or takes it out, and says which. */
private fun SheetDeps.flipWatchLater(id: String) {
  scope.launch {
    val saved = library.toggleWatchLater(id)
    snackbars.show(if (saved) "Saved to Watch later" else "Removed from Watch later", null)
  }
}

/** Puts a video in the queue with [add]; with nothing open there is no queue to put it in, so it plays. */
private fun SheetDeps.enqueue(id: String, add: (String) -> Unit) {
  sheets.close()
  if (controller.now().queue == null) play(PlayRequest(listOf(id))) else add(id)
}

/** The video menu, Save to folder and the YouTube app handoff, as sheets over the current screen. */
@Composable
fun rememberVideoActions(
  library: PlainTubeDatabase,
  controller: PlayerController,
  queue: QueueActions,
  sheets: Sheets,
  navigator: Navigator,
  snackbars: Snackbars,
  play: (PlayRequest) -> Unit,
): VideoActions {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val settings = appGraph.settings
  // Kept over the app being closed in the background: a part of a list can play in YouTube for hours.
  val nextParts = rememberSaveable { HashMap<Int, Int>() }
  val deps =
    SheetDeps(library, controller, queue, sheets, navigator, snackbars, scope, play, settings, nextParts) { ids ->
      sheets.close()
      val url = youTubeUrl(ids)
      if (url == null) {
        snackbars.show(CANNOT_OPEN, null)
      } else {
        controller.handOver()
        openInYouTube(context, url)
        // YouTube starts the first video at once; whether the others are ever watched, PlainTube cannot know.
        scope.launch { library.recordWatch(ids.first(), System.currentTimeMillis()) }
      }
    }
  return VideoActions(
    openMenu = { id -> sheets.open { MenuContent(id, deps) } },
    saveToFolder = { id -> sheets.open { SaveToFolderContent(id, deps) } },
    addToPlaylist = { id -> sheets.open { AddToPlaylistContent(id, deps) } },
    toggleWatchLater = deps::flipWatchLater,
    handoff = { request, fromButton -> sheets.open { HandoffContent(request, fromButton, deps) } },
    handoffList = deps::offerList,
  )
}

@Composable
private fun ColumnScope.MenuContent(id: String, deps: SheetDeps) {
  val row by remember(id) { deps.library.feed().observeRow(id) }.collectAsStateWithLifecycle(null)
  val watched by remember(id) { deps.library.history().observeWatched(id) }.collectAsStateWithLifecycle(false)
  val inWatchLater by
    remember(id) { deps.library.playlists().observeInWatchLater(id) }.collectAsStateWithLifecycle(false)
  val creatorId = row?.video?.creatorId
  val queue = deps.controller.now().queue
  val current = queue?.current == id
  VideoMenuSheet(
    title = row?.video?.title.orEmpty(),
    creatorName = row?.creatorName,
    marks = VideoMarks(watched, inWatchLater),
    actions =
      VideoMenuActions(
        onPlayNext = { deps.enqueue(id, deps.queue.addNext) }.takeIf { !current },
        onPlayLast = { deps.enqueue(id, deps.queue.addLast) }.takeIf { !current },
        onUnqueue = {
            deps.sheets.close()
            deps.queue.remove(id)
          }
            .takeIf { !current && queue?.ids.orEmpty().contains(id) },
        onAddToPlaylist = { deps.sheets.open { AddToPlaylistContent(id, deps) } },
        onSaveToFolder = { deps.sheets.open { SaveToFolderContent(id, deps) } },
        onToggleWatchLater = {
          deps.sheets.close()
          deps.flipWatchLater(id)
        },
        onToggleWatched = {
          deps.sheets.close()
          deps.scope.launch {
            if (watched) deps.library.history().forget(id) else deps.library.recordWatch(id, System.currentTimeMillis())
          }
        },
        onCreator =
          creatorId?.let { cid ->
            {
              deps.sheets.close()
              deps.controller.dock()
              deps.navigator.go(Creator(cid))
            }
          },
        onOpenInYouTube = { deps.sheets.open { HandoffContent(PlayRequest(listOf(id)), fromButton = true, deps) } },
        onHideChannel =
          creatorId?.let { cid ->
            {
              deps.sheets.close()
              hideChannel(deps.scope, deps.library, deps.snackbars, cid, row?.creatorName ?: "Channel")
            }
          },
      ),
  )
}

@Composable
private fun ColumnScope.SaveToFolderContent(id: String, deps: SheetDeps) {
  val library = deps.library
  val row by remember(id) { library.feed().observeRow(id) }.collectAsStateWithLifecycle(null)
  val creatorId = row?.video?.creatorId
  val folders by remember { library.folders().observeSummaries() }.collectAsStateWithLifecycle(emptyList())
  val viaCreator by
    remember(creatorId) { creatorId?.let { library.creators().observeFolderIds(it) } ?: flowOf(emptyList()) }
      .collectAsStateWithLifecycle(emptyList())
  val pinned by remember(id) { library.pins().observeFolderIds(id) }.collectAsStateWithLifecycle(emptyList())
  val picks = folders.map { summary ->
    val folderId = summary.folder.id
    val via = folderId in viaCreator
    FolderPick(folderId, summary.folder.name, checked = via || folderId in pinned, viaCreator = via)
  }
  SaveToFolderSheet(
    picks,
    onToggle = { folderId, on ->
      deps.scope.launch {
        if (on) library.pins().pin(FolderVideoEntity(folderId, id)) else library.pins().unpin(folderId, id)
      }
    },
    onDone = deps.sheets.close,
  )
}

@Composable
private fun ColumnScope.AddToPlaylistContent(id: String, deps: SheetDeps) {
  val library = deps.library
  val row by remember(id) { library.feed().observeRow(id) }.collectAsStateWithLifecycle(null)
  val playlists by remember { library.playlists().observeSummaries() }.collectAsStateWithLifecycle(emptyList())
  val holding by remember(id) { library.playlists().observePlaylistIds(id) }.collectAsStateWithLifecycle(emptyList())
  val picks =
    shownPlaylists(playlists).map { summary ->
      PlaylistPick(summary.playlist.id, summary.playlist.name, summary.videoCount, summary.playlist.id in holding)
    }
  AddToPlaylistSheet(
    title = row?.video?.title.orEmpty(),
    picks = picks,
    onToggle = { playlistId, on ->
      deps.scope.launch {
        if (on) library.addToPlaylist(playlistId, id) else library.removeFromPlaylist(playlistId, id)
      }
    },
    onCreate = { name ->
      deps.sheets.close()
      deps.scope.launch {
        library.createPlaylist(name, System.currentTimeMillis(), videoIds = listOf(id))
        deps.snackbars.show("Added to $name", null)
      }
    },
    onDone = deps.sheets.close,
  )
}

@Composable
private fun ColumnScope.HandoffContent(request: PlayRequest, fromButton: Boolean, deps: SheetDeps) {
  val id = request.videoIds.getOrNull(request.startIndex) ?: request.videoIds.firstOrNull() ?: return
  val row by remember(id) { deps.library.feed().observeRow(id) }.collectAsStateWithLifecycle(null)
  HandoffSheet(
    videoId = id,
    title = row?.video?.title.orEmpty(),
    fromButton = fromButton,
    onStay = {
      deps.sheets.close()
      if (!fromButton) deps.queue.play(request)
    },
    onOpen = { deps.openInApp(listOf(id)) },
  )
}
