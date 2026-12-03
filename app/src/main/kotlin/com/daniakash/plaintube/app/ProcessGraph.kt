package com.daniakash.plaintube.app

import android.content.Context
import androidx.lifecycle.ProcessLifecycleOwner
import com.daniakash.plaintube.modules.data.deviceStores
import com.daniakash.plaintube.modules.db.libraryDatabase
import com.daniakash.plaintube.modules.feeds.feedHttpClient
import com.daniakash.plaintube.modules.feeds.feedRefresher
import com.daniakash.plaintube.modules.feeds.networkWatch
import com.daniakash.plaintube.modules.feeds.youTubeFeedSource
import com.daniakash.plaintube.modules.playback.savedQueue
import com.daniakash.plaintube.modules.settings.settingsStore
import com.daniakash.plaintube.modules.updates.gitHubUpdateSource
import com.daniakash.plaintube.modules.updates.installedApp
import com.daniakash.plaintube.modules.updates.updateChecker
import com.daniakash.plaintube.modules.updates.updateHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private val graphLock = Any()

@Volatile private var shared: AppGraph? = null

/**
 * The process's one graph, made on the main thread by the first activity and kept for every later one. Its feed
 * refresher runs in a process-wide scope and follows the whole app's visibility, not one activity's.
 */
fun processGraph(context: Context): AppGraph =
  shared ?: synchronized(graphLock) { shared ?: newProcessGraph(context.applicationContext).also { shared = it } }

private fun newProcessGraph(app: Context): AppGraph {
  val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  val store = app.settingsStore
  val library = libraryDatabase(app)
  // OkHttp's set-up is slow on a busy phone, so the first feed fetch builds the client off the main thread.
  val http = lazy { feedHttpClient(app) }
  val graph =
    AppGraph(
      library = library,
      settings = store,
      queue = savedQueue(scope, library),
      feeds =
        feedRefresher(
          scope,
          library,
          store,
          debugFeedSource(youTubeFeedSource(http), app),
          networkWatch(app),
          trace = ::traceFeeds,
        ),
      stores = deviceStores(app, http),
      updates =
        updateChecker(
          scope,
          store,
          debugUpdateSource(gitHubUpdateSource(lazy { updateHttpClient(http.value) }), app),
          installedApp(app),
        ),
    )
  traceInvalidations(library)
  scheduleFeeds(ProcessLifecycleOwner.get().lifecycle, scope, graph)
  return graph
}
