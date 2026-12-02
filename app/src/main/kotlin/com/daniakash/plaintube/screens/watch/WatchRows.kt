package com.daniakash.plaintube.screens.watch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.playback.WatchTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Videos are read in steps of this many, and this many are kept ready below the last one in view. */
private const val STEP = 60
private const val AHEAD = 30

private fun stepsFor(count: Int): Int = (count + STEP - 1) / STEP * STEP

private fun PlainTubeDatabase.tabRows(tab: WatchTab, creatorId: String?, limit: Int): Flow<List<FeedRow>> =
  when (tab) {
    WatchTab.Queue -> feed().observeQueue()
    WatchTab.NoFolder -> flowOf(emptyList())
    WatchTab.Channel -> creatorId?.let { feed().observeByCreator(it, limit) } ?: flowOf(emptyList())
    is WatchTab.Folder -> feed().observeInFolder(tab.id, limit)
  }

/**
 * The videos of [tab], null before the first read. Only the open tab reads the library, further down as the list gets
 * near its end; the others keep what they had, so going back to one finds its place at once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun rememberTabRows(tab: WatchTab, creatorId: String?, memory: WatchMemory): List<FeedRow>? {
  val db = appGraph.library
  val key = listKey(tab, creatorId)
  val lifecycle = LocalLifecycleOwner.current
  // The library and the scroll position change on their own, with no event handler to read in.
  LaunchedEffect(db, memory, key, lifecycle) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
      var limit = stepsFor((memory.rows[key]?.size ?: 0).coerceAtLeast(1))
      snapshotFlow { memory.list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
        .map { last ->
          limit = stepsFor(last + AHEAD).coerceAtLeast(limit)
          // The queue is always read whole, so scrolling it asks for nothing new.
          if (tab == WatchTab.Queue) 0 else limit
        }
        .distinctUntilChanged()
        .flatMapLatest { db.tabRows(tab, creatorId, it).distinctUntilChanged().flowOn(Dispatchers.Default) }
        .collect { memory.rows[key] = it }
    }
  }
  return memory.rows[key]
}
