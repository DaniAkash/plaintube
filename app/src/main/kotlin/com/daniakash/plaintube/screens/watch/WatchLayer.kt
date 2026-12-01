package com.daniakash.plaintube.screens.watch

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import com.daniakash.plaintube.components.player.EmbedPlayer
import com.daniakash.plaintube.components.player.PlayerController
import com.daniakash.plaintube.components.player.PlayerSurface
import com.daniakash.plaintube.components.player.playerSize
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.ui.motion.watchIn
import com.daniakash.plaintube.ui.motion.watchOut
import kotlin.math.roundToInt

/**
 * The watch view over the whole app. It slides up from the bottom when a video starts and back down when closed. The
 * layer only moves: it is placed lower, never drawn through a transformed or translucent layer, because YouTube's
 * player inside it must stay untouched.
 */
@Composable
fun WatchLayer(
  controller: PlayerController,
  player: EmbedPlayer?,
  actions: WatchActions,
  now: Long,
  modifier: Modifier = Modifier,
) {
  val open = controller.expanded && controller.queue != null
  val openness = remember { Animatable(0f) }
  var lastQueue by remember { mutableStateOf<PlayQueue?>(null) }
  // Keeps the last video on screen while the closing slide plays.
  SideEffect { controller.queue?.let { lastQueue = it } }
  // Plays the slide whenever the watch view opens or closes.
  LaunchedEffect(open) { openness.animateTo(if (open) 1f else 0f, if (open) watchIn() else watchOut()) }
  val queue = controller.queue ?: lastQueue
  if (queue == null || (!open && openness.value == 0f)) return
  BoxWithConstraints(modifier.fillMaxSize()) {
    val height = constraints.maxHeight
    Box(Modifier.fillMaxSize().offset { IntOffset(0, ((1f - openness.value) * height).roundToInt()) }) {
      WatchView(
        queue,
        controller.playing,
        rememberWatchData(queue),
        now,
        actions,
        openness = { openness.value },
      ) {
        if (player != null) PlayerSurface(player) else Box(Modifier.playerSize().background(StageInk))
      }
    }
  }
}
