package com.daniakash.plaintube.screens.namefolders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.FolderSummary

/** What Name your folders shows: the folders so far and how many creators still need one. */
data class NameFoldersData(val folders: List<FolderSummary>?, val unsorted: Int)

@Composable
fun rememberNameFoldersData(): NameFoldersData {
  val db = appGraph.library
  val folders by remember(db) { db.folders().observeSummaries() }.collectAsStateWithLifecycle(null)
  val unsorted by remember(db) { db.creators().observeUnsortedCount() }.collectAsStateWithLifecycle(0)
  return NameFoldersData(folders, unsorted)
}
