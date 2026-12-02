package com.daniakash.plaintube.screens.watch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.video.LocalQueuePlaces
import com.daniakash.plaintube.modules.db.RunningTime
import com.daniakash.plaintube.modules.db.SUMMARY_QUIET_MS
import com.daniakash.plaintube.modules.db.settled
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.ui.format.totalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn

/** Queued videos are read in steps of this many, and this many are kept ready around those in view. */
private const val STEP = 20
private const val AROUND = 30

/** The places from [first] to [last] in view, with some around them, in a queue of [size]. */
fun queueWindow(first: Int, last: Int, size: Int): IntRange {
  val from = ((first - AROUND).coerceAtLeast(0) / STEP) * STEP
  val to = ((last + AROUND) / STEP + 1) * STEP
  return from until to.coerceAtMost(size)
}

/**
 * Reads the queue's videos that are in view, and those near them, into [memory]. A playing video saves its place every
 * few seconds, which makes the library ask again for everything being read, so that is never the whole queue.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
internal fun ReadQueueRows(queue: State<PlayQueue>, memory: WatchMemory) {
  val db = appGraph.library
  val places = LocalQueuePlaces.current
  val lifecycle = LocalLifecycleOwner.current
  // The library, the queue and the scroll position change on their own, with no event handler to read in.
  LaunchedEffect(db, memory, places, lifecycle) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
      snapshotFlow {
        val now = queue.value
        val inView =
          memory.list.layoutInfo.visibleItemsInfo.mapNotNull { item ->
            queuedId(item.key)?.let { places.value?.positions?.get(it) }
          }
        queueWindow(inView.minOrNull() ?: now.index, inView.maxOrNull() ?: now.index, now.ids.size) to now.ids
      }
        .distinctUntilChanged()
        .flatMapLatest { (window, ids) ->
          db.feed().observeRows(ids.slice(window)).distinctUntilChanged().flowOn(Dispatchers.Default)
        }
        .collect { rows -> rows.forEach { row -> memory.queued[row.video.id] = row } }
    }
  }
}

/** How long what is up next runs, "Over" it when some lengths are not known, or nothing when none is. */
fun aheadTime(time: RunningTime?, videos: Int): String {
  val seconds = time?.seconds?.takeIf { it > 0 } ?: return ""
  return if (time.known < videos) "Over ${totalTime(seconds)}" else totalTime(seconds)
}

@Composable
internal fun rememberAheadTime(queue: PlayQueue): String {
  val db = appGraph.library
  val time by
    remember(db, queue.current) { db.queue.observeAhead(queue.current).settled(SUMMARY_QUIET_MS) }
      .collectAsStateWithLifecycle(null)
  return aheadTime(time, queue.ids.lastIndex - queue.index)
}
