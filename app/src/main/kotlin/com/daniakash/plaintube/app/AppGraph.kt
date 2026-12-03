package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.daniakash.plaintube.modules.data.DeviceStores
import com.daniakash.plaintube.modules.data.OpenedBackup
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.feeds.FeedRefresher
import com.daniakash.plaintube.modules.feeds.NoFeedRefresh
import com.daniakash.plaintube.modules.playback.SavedQueue
import com.daniakash.plaintube.modules.playback.savedQueue
import com.daniakash.plaintube.modules.takeout.ImportDraft
import com.daniakash.plaintube.modules.updates.NoUpdateChecks
import com.daniakash.plaintube.modules.updates.UpdateChecker
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * What screens need from outside Compose: the library, the settings store, an import or a restore in progress, feeds,
 * the caches kept beside them and PlainTube's own updates. [queue] is the one queue of the process. [screenDrawn] turns
 * true once the first screen is on the display.
 */
data class AppGraph(
  val library: PlainTubeDatabase,
  val settings: DataStore<Preferences>,
  val queue: SavedQueue = savedQueue(MainScope(), library),
  val importDraft: MutableState<ImportDraft?> = mutableStateOf(null),
  val restoreDraft: MutableState<OpenedBackup?> = mutableStateOf(null),
  val feeds: FeedRefresher = NoFeedRefresh,
  val stores: DeviceStores = DeviceStores(),
  val updates: UpdateChecker = NoUpdateChecks,
  val screenDrawn: MutableStateFlow<Boolean> = MutableStateFlow(false),
)

val LocalAppGraph = staticCompositionLocalOf<AppGraph?> { null }

/** The graph the activity (or a test) provides. */
val appGraph: AppGraph
  @Composable @ReadOnlyComposable get() = checkNotNull(LocalAppGraph.current) { "No AppGraph provided" }
