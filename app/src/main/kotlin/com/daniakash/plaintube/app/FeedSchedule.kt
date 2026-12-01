package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.daniakash.plaintube.modules.data.keepWithinThirtyDays
import kotlinx.coroutines.launch

/**
 * When the app comes on screen: refreshes stale feeds, then deletes or hides YouTube data older than 30 days.
 * Refreshing stops when the app leaves the screen; nothing runs in the background.
 */
@Composable
fun FeedSchedule(graph: AppGraph, onboarded: Boolean, now: () -> Long = System::currentTimeMillis) {
  val scope = rememberCoroutineScope()
  LifecycleEventEffect(Lifecycle.Event.ON_START) {
    if (onboarded) {
      val refresh = graph.feeds.refreshIfStale()
      scope.launch {
        refresh?.join()
        keepWithinThirtyDays(graph.library, graph.settings, graph.stores, now())
      }
    }
  }
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { graph.feeds.pause() }
}
