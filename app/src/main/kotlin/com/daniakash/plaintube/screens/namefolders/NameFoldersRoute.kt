package com.daniakash.plaintube.screens.namefolders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.SortCreators
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.createFolder
import kotlinx.coroutines.launch

@Composable
fun NameFoldersRoute(nav: Navigator) {
  val db = appGraph.library
  val scope = rememberCoroutineScope()
  val data = rememberNameFoldersData()
  val folders = data.folders ?: return
  NameFoldersScreen(
    folders = folders,
    unsorted = data.unsorted,
    onAdd = { name -> scope.launch { db.createFolder(name, now = System.currentTimeMillis()) } },
    onSort = { nav.go(SortCreators) },
  )
}
