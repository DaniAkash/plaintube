package com.daniakash.plaintube.screens.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.DebugLinks
import com.daniakash.plaintube.app.History
import com.daniakash.plaintube.app.ImportPick
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.PlaylistDetail
import com.daniakash.plaintube.app.SortCreators
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.creator.rememberOpenAddChannel
import com.daniakash.plaintube.components.creator.showChannel
import com.daniakash.plaintube.components.feedback.LocalSnackbars
import com.daniakash.plaintube.modules.db.ensureWatchLater
import kotlinx.coroutines.launch

@Composable
fun LibraryRoute(nav: Navigator) {
  val db = appGraph.library
  val scope = rememberCoroutineScope()
  val snackbars = LocalSnackbars.current
  val addChannel = rememberOpenAddChannel()
  val data = rememberLibraryData() ?: return
  LibraryScreen(
    data,
    LibraryActions(
      onWatchLater = { scope.launch { nav.go(PlaylistDetail(db.ensureWatchLater().id)) } },
      onHistory = { nav.go(History) },
      onReimport = { nav.go(ImportPick) },
      onSort = { nav.go(SortCreators) },
      onCreator = { nav.go(Creator(it)) },
      onShow = { creator -> showChannel(scope, db, snackbars, creator.id, creator.name) },
      onAddChannel = addChannel,
      extraLinks = DebugLinks.map { (label, target) -> label to { nav.go(target) } },
    ),
  )
}
