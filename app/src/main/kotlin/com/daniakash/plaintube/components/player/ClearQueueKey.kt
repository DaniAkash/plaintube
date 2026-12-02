package com.daniakash.plaintube.components.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import kotlinx.coroutines.delay

private const val ARMED_MS = 4_000L

/** Clears a queue of [count] videos with a second tap; the first one only asks, and is forgotten after a moment. */
@Composable
fun ClearQueueKey(count: Int, onClear: () -> Unit, modifier: Modifier = Modifier) {
  var armed by remember { mutableStateOf(false) }
  if (armed) {
    // Puts the question away when no second tap follows.
    LaunchedEffect(Unit) {
      delay(ARMED_MS)
      armed = false
    }
  }
  Key(
    if (armed) "Tap again to clear $count" else "Clear",
    onClick = {
      if (armed) onClear()
      armed = !armed
    },
    modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    style = KeyStyle.Ghost,
    size = KeySize.Small,
  )
}
