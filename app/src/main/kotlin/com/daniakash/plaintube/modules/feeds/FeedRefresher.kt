package com.daniakash.plaintube.modules.feeds

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val REFUSED_COOLDOWN_MS = 60L * 60 * 1000

/** What the app shows about refreshing feeds. [stopped] says why the last refresh ended early. */
data class FeedStatus(
  val running: Boolean = false,
  val checked: Int = 0,
  val total: Int = 0,
  val stopped: StopReason? = null,
)

/**
 * Starts and stops feed refreshes; starting returns the refresh in progress. A refresh only ever starts from something
 * the user did (opening the app with stale feeds, pulling to refresh, finishing an import) and stops when the app
 * leaves the screen; nothing runs in the background.
 */
data class FeedRefresher(
  val status: State<FeedStatus>,
  val refreshIfStale: () -> Job?,
  val refreshNow: () -> Job?,
  val pause: () -> Unit,
)

/** A refresher that never fetches. */
val NoFeedRefresh =
  FeedRefresher(mutableStateOf(FeedStatus()), refreshIfStale = { null }, refreshNow = { null }, pause = {})

/** Everything one refresh needs. */
private data class RefreshContext(
  val library: PlainTubeDatabase,
  val settings: DataStore<Preferences>,
  val source: ChannelVideoSource,
  val now: () -> Long,
  val random: Random,
)

/** Runs one refresh unless the feeds are fresh and it was not forced; null when nothing ran. */
private suspend fun RefreshContext.run(force: Boolean, status: MutableState<FeedStatus>): RefreshResult? {
  val due = force || isFeedStale(settings.appSettings().first().lastFeedRefreshAt, now())
  val ids =
    if (due) library.creators().all().filter { it.followed }.sortedBy { it.addedAt }.map { it.id } else emptyList()
  if (ids.isEmpty()) return null
  status.value = FeedStatus(running = true, total = ids.size)
  val result =
    refreshChannels(ids, source, store = { library.storeFeedVideos(it, now()) }, random) { progress ->
      status.value = status.value.copy(checked = progress.checked, total = progress.total)
    }
  status.value = FeedStatus(stopped = (result as? RefreshResult.Stopped)?.reason)
  if (result is RefreshResult.Done) settings.updateSettings { it.copy(lastFeedRefreshAt = now()) }
  return result
}

/**
 * Refreshes followed creators' uploads from [source] in [scope]. After YouTube refuses, further refreshes wait an hour,
 * even when asked for.
 */
fun feedRefresher(
  scope: CoroutineScope,
  library: PlainTubeDatabase,
  settings: DataStore<Preferences>,
  source: ChannelVideoSource,
  now: () -> Long = System::currentTimeMillis,
  random: Random = Random.Default,
): FeedRefresher {
  val context = RefreshContext(library, settings, source, now, random)
  val status = mutableStateOf(FeedStatus())
  var job: Job? = null
  var refusedUntil = 0L

  fun start(force: Boolean): Job? {
    val running = job?.takeIf { it.isActive }
    return when {
      running != null -> running
      now() < refusedUntil -> null
      else ->
        scope
          .launch {
            val result = context.run(force, status)
            if ((result as? RefreshResult.Stopped)?.reason == StopReason.Refused) {
              refusedUntil = now() + REFUSED_COOLDOWN_MS
            }
          }
          .also { job = it }
    }
  }

  fun pause() {
    job?.cancel()
    job = null
    if (status.value.running) status.value = FeedStatus()
  }

  return FeedRefresher(status, refreshIfStale = { start(force = false) }, refreshNow = { start(force = true) }, ::pause)
}
