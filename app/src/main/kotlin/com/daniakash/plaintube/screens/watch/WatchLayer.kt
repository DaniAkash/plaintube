package com.daniakash.plaintube.screens.watch

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import com.daniakash.plaintube.components.player.PlayerController
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.ui.motion.watchIn
import com.daniakash.plaintube.ui.motion.watchOut
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The watch view over the whole app. It slides up from the bottom when a video starts or the dock expands, and back
 * down when the player docks or stops. It is only ever placed lower, never transformed as a whole, so the player that
 * follows its slot stays untouched.
 */
@Composable
fun WatchLayer(
  controller: PlayerController,
  playerSlot: MutableState<Rect?>,
  actions: WatchActions,
  now: Long,
  modifier: Modifier = Modifier,
) {
  val open = controller.watching
  val openness = remember { Animatable(0f) }
  var lastQueue by remember { mutableStateOf<PlayQueue?>(null) }
  // Keeps the last video on screen while the closing slide plays.
  SideEffect { controller.queue?.let { lastQueue = it } }
  // Plays the slide whenever the watch view opens or closes.
  LaunchedEffect(open) { openness.animateTo(if (open) 1f else 0f, if (open) watchIn() else watchOut()) }
  val opening = controller.opening
  val memory = remember(opening.count) { WatchMemory() }
  val queue = controller.queue ?: lastQueue
  if (queue == null || (!open && openness.value == 0f)) return
  val data = rememberWatchData(queue, opening, memory)
  val scope = rememberCoroutineScope()
  // Opening the queue from the dock or the bar is asked for outside this view.
  LaunchedEffect(opening.atTabs, memory) {
    if (opening.atTabs > memory.seenAtTabs.intValue) memory.list.scrollToItem(TABS_ITEM)
    memory.seenAtTabs.intValue = opening.atTabs
  }
  val onTab = { tab: WatchTab ->
    if (tab == data.tab) {
      if (memory.list.firstVisibleItemIndex >= TABS_ITEM) scope.launch { memory.list.animateScrollToItem(TABS_ITEM) }
    } else {
      memory.switchList(listKey(data.tab, data.source.creatorId), listKey(tab, data.source.creatorId))
      actions.onTab(tab)
    }
  }
  BoxWithConstraints(modifier.fillMaxSize()) {
    val height = constraints.maxHeight
    Box(Modifier.fillMaxSize().offset { IntOffset(0, ((1f - openness.value) * height).roundToInt()) }) {
      WatchView(
        queue,
        controller.playing,
        data,
        memory,
        now,
        actions.copy(onTab = onTab),
        openness = { openness.value },
        playerSlot = playerSlot,
      )
    }
  }
}
