package com.daniakash.plaintube.screens.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.SortCreators
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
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
  val saved = settings ?: return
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
  )
}
