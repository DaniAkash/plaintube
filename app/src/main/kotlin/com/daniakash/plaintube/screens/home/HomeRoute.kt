package com.daniakash.plaintube.screens.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.SortCreators
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest

@Composable
fun HomeRoute(nav: Navigator, now: () -> Long = System::currentTimeMillis) {
  val feeds = appGraph.feeds
  val play = LocalPlayQueue.current
  var chip by rememberSaveable { mutableStateOf<Long?>(null) }
  val data = rememberHomeData(chip)
  HomeScreen(
    data,
    remember { now() },
    HomeActions(
      onChip = { chip = it },
      onPlay = { row -> play(PlayRequest(listOf(row.video.id))) },
      onCreator = { id -> nav.go(Creator(id)) },
      onSort = { nav.go(SortCreators) },
      onRefresh = { feeds.refreshNow() },
    ),
  )
}
