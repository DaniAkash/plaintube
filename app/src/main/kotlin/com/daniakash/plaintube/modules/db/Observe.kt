package com.daniakash.plaintube.modules.db

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** How long folder counts wait for writes to settle before they are counted again. */
const val SUMMARY_QUIET_MS = 1_000L

/**
 * A database observation that emits its first result at once, then only results that differ, each after [quietMs]
 * without a newer one. Room re-runs a query on every write to its tables; this keeps a burst of writes to one redraw.
 */
@OptIn(FlowPreview::class)
fun <T> Flow<T>.settled(quietMs: Long): Flow<T> = flow {
  var first = true
  emitAll(
    distinctUntilChanged().debounce {
      if (first) {
        first = false
        0L
      } else {
        quietMs
      }
    },
  )
}

/**
 * Folders with their counts, as [FolderDao.observeSummaries] gives them, settled so a refresh does not recount often.
 */
fun PlainTubeDatabase.folderSummaries(): Flow<List<FolderSummary>> =
  folders().observeSummaries().settled(SUMMARY_QUIET_MS)
