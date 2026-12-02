package com.daniakash.plaintube.app

import com.daniakash.plaintube.components.feedback.SnackAction
import com.daniakash.plaintube.components.feedback.Snackbars
import com.daniakash.plaintube.components.playlist.RenamePlaylistSheet
import com.daniakash.plaintube.components.sheets.Sheets
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.SavedPlaylist
import com.daniakash.plaintube.modules.db.renamePlaylist
import com.daniakash.plaintube.modules.db.saveAsPlaylist
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What saving the queue as a playlist needs from the shell. */
internal data class PlaylistDeps(
  val library: PlainTubeDatabase,
  val sheets: Sheets,
  val snackbars: Snackbars,
  val scope: CoroutineScope,
)

/** Saves the queued [videoIds] as a playlist in their order and says which, with a way to rename it. */
internal fun PlaylistDeps.save(videoIds: List<String>) {
  scope.launch {
    val saved = library.saveAsPlaylist(videoIds, System.currentTimeMillis())
    val what = if (saved.isNew) "Saved as" else "Already saved as"
    snackbars.offer("$what ${saved.name}", listOf(SnackAction("Rename") { rename(saved) }))
  }
}

private fun PlaylistDeps.rename(saved: SavedPlaylist) = sheets.open {
  RenamePlaylistSheet(saved.name, onCancel = sheets.close) { name ->
    sheets.close()
    scope.launch {
      library.renamePlaylist(saved.id, name)
      snackbars.show("Renamed to $name", null)
    }
  }
}
