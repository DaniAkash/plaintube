package com.daniakash.plaintube.screens.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.FolderDetail
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.modules.playback.LocalPlayQueue
import com.daniakash.plaintube.modules.playback.PlayRequest

@Composable
fun SearchRoute(nav: Navigator, now: () -> Long = System::currentTimeMillis) {
  var query by rememberSaveable { mutableStateOf("") }
  val play = LocalPlayQueue.current
  SearchScreen(
    query,
    rememberSearchResults(query),
    remember { now() },
    SearchActions(
      onQuery = { query = it },
      onFolder = { nav.go(FolderDetail(it)) },
      onCreator = { nav.go(Creator(it)) },
      onPlay = { play(PlayRequest(listOf(it))) },
    ),
  )
}
