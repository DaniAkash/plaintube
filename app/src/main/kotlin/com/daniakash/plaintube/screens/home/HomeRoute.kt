package com.daniakash.plaintube.screens.home

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.LocalVideoPlaying
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.SortCreators
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.components.updates.UpdateCard
import com.daniakash.plaintube.components.updates.showUpdate
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.modules.updates.UpdateManifest
import com.daniakash.plaintube.modules.updates.UpdateStatus
import kotlinx.coroutines.launch

/** Home opens on the tab chosen last, even after the app was closed. */
@Composable
fun HomeRoute(nav: Navigator, now: () -> Long = System::currentTimeMillis) {
  val graph = appGraph
  val feeds = graph.feeds
  val play = LocalPlayQueue.current
  val scope = rememberCoroutineScope()
  val settings by remember(graph) { graph.settings.appSettings() }.collectAsStateWithLifecycle(null)
  var shownAt by remember { mutableLongStateOf(now()) }
  var chosen by rememberSaveable { mutableStateOf<String?>(null) }
  val status by graph.updates.status.collectAsStateWithLifecycle()
  val saved = settings ?: return
  val updates = status ?: return
  val card = rememberUpdateCard(updates, now)
  val data = rememberHomeData(homeTabOf(chosen ?: saved.homeTab))
  HomeScreen(
    data,
    shownAt,
    HomeActions(
      onTab = { tab ->
        val key = homeTabKey(tab)
        chosen = key
        scope.launch { graph.settings.updateSettings { it.copy(homeTab = key) } }
      },
      onPlay = { card -> play(PlayRequest(listOf(card.id), folderId = (data.tab as? HomeTab.Folder)?.id)) },
      onCreator = { id -> nav.go(Creator(id)) },
      onSort = { nav.go(SortCreators) },
      onRefresh = {
        shownAt = now()
        feeds.refreshNow(channelGroupOf(data.tab))
      },
    ),
  ) {
    if (card != null) UpdateNotice(card, updates)
  }
}

/** The card about a newer PlainTube. */
@Composable
private fun UpdateNotice(card: UpdateManifest, status: UpdateStatus) {
  val updates = appGraph.updates
  val sheets = LocalSheets.current
  val context = LocalContext.current
  UpdateCard(
    card,
    onGet = { sheets.showUpdate(status.offer?.update ?: card, status.installed, updates, context) },
    onLater = updates.later,
    modifier = Modifier.padding(top = 18.dp),
  )
}

/**
 * The update to show above the feed: the one known when Home opened or the app came back, so that the feed never moves
 * down under someone looking at it. Once a video plays it is gone until the next time.
 */
@Composable
private fun rememberUpdateCard(status: UpdateStatus, now: () -> Long): UpdateManifest? {
  val updates = appGraph.updates
  val playing by rememberUpdatedState(LocalVideoPlaying.current)
  fun known() = if (playing) null else updates.status.value?.card(now())
  var opened by remember { mutableStateOf(known()) }
  LifecycleEventEffect(Lifecycle.Event.ON_START) { opened = known() }
  // Playback starts and stops in the player, with no event handler here.
  LaunchedEffect(playing) { if (playing) opened = null }
  return opened?.takeIf { !playing && status.card(now()) != null }
}
