package com.daniakash.plaintube.screens.creator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.ScreenTopBar
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.creator.hideChannel
import com.daniakash.plaintube.components.creator.showChannel
import com.daniakash.plaintube.components.feedback.LocalSnackbars
import com.daniakash.plaintube.components.folder.rememberOpenNewFolder
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.modules.db.removeCreator
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.ui.theme.plainTubeColors
import kotlinx.coroutines.launch

@Composable
fun CreatorRoute(route: Creator, nav: Navigator, now: () -> Long = System::currentTimeMillis) {
  val db = appGraph.library
  val scope = rememberCoroutineScope()
  val sheets = LocalSheets.current
  val snackbars = LocalSnackbars.current
  val play = LocalPlayQueue.current
  val data = rememberCreatorData(route.id)
  val creator = data?.creator
  ScreenTopBar(route, creator?.name ?: "Creator")
  val addToNew =
    rememberOpenNewFolder(
      onCreated = { folderId ->
        scope.launch { db.folders().addCreators(listOf(FolderCreatorEntity(folderId, route.id))) }
      },
    )
  if (data == null || creator == null) return
  CreatorScreen(
    creator,
    data.folders,
    data.memberOf,
    data.videos,
    remember { now() },
    CreatorActions(
      onToggleFolder = { folderId, on ->
        scope.launch {
          if (on) db.folders().addCreators(listOf(FolderCreatorEntity(folderId, creator.id)))
          else db.folders().removeCreator(folderId, creator.id)
        }
      },
      onNewFolder = addToNew,
      onPlay = { video -> play(PlayRequest(listOf(video.id))) },
      onHide = { hideChannel(scope, db, snackbars, creator.id, creator.name) },
      onShow = { showChannel(scope, db, snackbars, creator.id, creator.name) },
      onRemove = {
        sheets.open {
          RemoveCreatorSheet(
            creator.name,
            onKeep = sheets.close,
            onRemove = {
              sheets.close()
              nav.back()
              scope.launch {
                db.removeCreator(creator.id)
                snackbars.show("${creator.name} removed", null)
              }
            },
          )
        }
      },
    ),
    gone = data.gone,
  )
}

/** Confirms removing a creator, and says what stays and how they come back. */
@Composable
fun ColumnScope.RemoveCreatorSheet(name: String, onKeep: () -> Unit, onRemove: () -> Unit) {
  val colors = plainTubeColors
  Text(
    "Remove $name?",
    style = MaterialTheme.typography.titleLarge,
    color = colors.text,
    modifier = Modifier.semantics { heading() },
  )
  Text(
    "Their videos leave your feeds and folders. Playlists and history keep what you saved. Importing your Takeout " +
      "file again brings them back if they are still in it.",
    style = MaterialTheme.typography.bodyMedium,
    color = colors.muted,
    modifier = Modifier.padding(top = 4.dp),
  )
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Keep", onClick = onKeep, modifier = Modifier.weight(1f))
    Key("Remove", onClick = onRemove, modifier = Modifier.weight(1f))
  }
}
