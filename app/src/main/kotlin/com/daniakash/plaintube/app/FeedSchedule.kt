package com.daniakash.plaintube.app

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.daniakash.plaintube.modules.data.cleanUpOverdue
import com.daniakash.plaintube.modules.data.keepWithinThirtyDays
import com.daniakash.plaintube.modules.settings.appSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Whenever the app comes on screen, once its first screen is drawn: deletes or hides YouTube data already older than 30
 * days, refreshes stale feeds, then cleans up again what the refresh did not renew. All of it stops when the app leaves
 * the screen; nothing runs in the background. A clean-up cut short is safe: its database work is one transaction, and
 * the next one does whatever is left. [lifecycle] is the whole app's, so a new or rotated activity neither stops nor
 * restarts a refresh. Beside it, and without waiting for it, PlainTube looks for its own updates when that is due, once
 * the user is past onboarding and has agreed to the current policy.
 */
fun scheduleFeeds(
  lifecycle: Lifecycle,
  scope: CoroutineScope,
  graph: AppGraph,
  now: () -> Long = System::currentTimeMillis,
  onboarded: suspend () -> Boolean = { graph.settings.appSettings().first().onboarded },
) {
  var starting: Job? = null
  var checking: Job? = null
  // A clean-up that leaving the app cancelled may still be finishing a step when the next visit starts its own.
  val cleaning = Mutex()
  lifecycle.addObserver(
    LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> {
          starting = scope.launch {
            graph.screenDrawn.first { it }
            if (onboarded()) {
              cleaning.withLock { cleanUpOverdue(graph.library, graph.settings, graph.stores, now()) }
              graph.feeds.refreshIfStale()?.join()
              cleaning.withLock { keepWithinThirtyDays(graph.library, graph.settings, graph.stores, now()) }
            }
          }
          checking = scope.launch {
            graph.screenDrawn.first { it }
            graph.settings.appSettings().first { startRoute(it) == Home }
            graph.updates.checkIfDue()
          }
        }
        Lifecycle.Event.ON_STOP -> {
          starting?.cancel()
          graph.feeds.pause()
          checking?.cancel()
          graph.updates.stop()
        }
        else -> Unit
      }
    },
  )
}
