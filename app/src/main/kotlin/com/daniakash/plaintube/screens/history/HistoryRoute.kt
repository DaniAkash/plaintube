package com.daniakash.plaintube.screens.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.History
import com.daniakash.plaintube.app.ScreenTopBar
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.ui.icons.LucideTrash
import kotlinx.coroutines.launch

/** How many of the latest watched videos History lists. */
const val HISTORY_LIMIT = 500

@Composable
fun HistoryRoute(route: History, now: () -> Long = System::currentTimeMillis) {
  val db = appGraph.library
  val scope = rememberCoroutineScope()
  val sheets = LocalSheets.current
  val play = LocalPlayQueue.current
  val rows by remember(db) { db.feed().observeHistory(HISTORY_LIMIT) }.collectAsStateWithLifecycle(null)
  val total by remember(db) { db.library().observeHistoryCount() }.collectAsStateWithLifecycle(0)
  val clear = {
    sheets.open {
      ClearHistorySheet(
        onKeep = sheets.close,
        onClear = {
          sheets.close()
          scope.launch { db.history().clear() }
        },
      )
    }
  }
  ScreenTopBar(route, title = null) { if (total > 0) PlainIconButton(LucideTrash, "Clear history", clear, bare = true) }
  val list = rows ?: return
  HistoryScreen(
    list,
    total,
    remember { now() },
    onPlay = { row -> play(PlayRequest(listOf(row.video.id))) },
  )
}
