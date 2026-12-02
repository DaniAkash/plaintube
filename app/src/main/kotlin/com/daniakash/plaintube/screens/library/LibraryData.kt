package com.daniakash.plaintube.screens.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.CreatorFolder
import com.daniakash.plaintube.modules.db.PlaylistSummary
import com.daniakash.plaintube.modules.settings.appSettings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything the Library tab shows. */
data class LibraryData(
  val followed: List<CreatorEntity>,
  val unsorted: List<CreatorEntity>,
  val hidden: List<CreatorEntity>,
  val foldersByCreator: Map<String, List<String>>,
  val watchLater: PlaylistSummary?,
  val historyCount: Int,
  val lastImportAt: Long?,
)

/** What the Library tab can ask for. */
data class LibraryActions(
  val onWatchLater: () -> Unit,
  val onHistory: () -> Unit,
  val onReimport: () -> Unit,
  val onSort: () -> Unit,
  val onCreator: (String) -> Unit,
  val onShow: (CreatorEntity) -> Unit,
  val onAddChannel: () -> Unit = {},
  val extraLinks: List<Pair<String, () -> Unit>> = emptyList(),
)

/** Folder names for each creator, in folder order. */
fun foldersByCreator(links: List<CreatorFolder>): Map<String, List<String>> =
  links.groupBy({ it.creatorId }, { it.folderName })

/** "Dec 1", in the phone's language and time zone. */
fun shortDate(at: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
  DateTimeFormatter.ofPattern("MMM d", locale).format(Instant.ofEpochMilli(at).atZone(zone))

@Composable
fun rememberLibraryData(): LibraryData? {
  val graph = appGraph
  val db = graph.library
  val followed by remember(db) { db.creators().observeFollowed() }.collectAsStateWithLifecycle(null)
  val unsorted by remember(db) { db.creators().observeUnsorted() }.collectAsStateWithLifecycle(emptyList())
  val hidden by remember(db) { db.library().observeHidden() }.collectAsStateWithLifecycle(emptyList())
  val links by remember(db) { db.library().observeCreatorFolders() }.collectAsStateWithLifecycle(emptyList())
  val playlists by remember(db) { db.playlists().observeSummaries() }.collectAsStateWithLifecycle(emptyList())
  val history by remember(db) { db.library().observeHistoryCount() }.collectAsStateWithLifecycle(0)
  val settings by remember(graph) { graph.settings.appSettings() }.collectAsStateWithLifecycle(null)
  val creators = followed ?: return null
  return LibraryData(
    followed = creators,
    unsorted = unsorted,
    hidden = hidden,
    foldersByCreator = remember(links) { foldersByCreator(links) },
    watchLater = playlists.firstOrNull { it.playlist.isWatchLater },
    historyCount = history,
    lastImportAt = settings?.lastImportAt,
  )
}
