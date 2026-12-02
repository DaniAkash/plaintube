package com.daniakash.plaintube.components.video

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.daniakash.plaintube.modules.playback.QueuePlaces
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** Where videos stand in the queue, null while there is none; the shell provides it. */
val LocalQueuePlaces = staticCompositionLocalOf<State<QueuePlaces?>> { mutableStateOf(null) }

/** Whether there is a queue, so that playing a whole list adds to it. */
val hasQueue: Boolean
  @Composable get() = LocalQueuePlaces.current.value != null

/** The line under a video's title: [now] when given, where it stands in the queue when it is in it, or [text]. */
@Composable
fun VideoSubtitle(
  videoId: String,
  text: String,
  modifier: Modifier = Modifier,
  style: TextStyle = MaterialTheme.typography.bodySmall,
  now: String? = null,
) {
  val colors = plainTubeColors
  val places = LocalQueuePlaces.current
  // Every card on screen reads the queue; only those whose own words change are drawn again.
  val queued by remember(places, videoId) { derivedStateOf { places.value?.note(videoId) } }
  val note = now ?: queued
  val shown = note ?: text
  if (shown.isEmpty()) return
  Text(
    shown,
    style = if (note == null) style else style.copy(fontWeight = FontWeight.SemiBold),
    color = if (note == null) colors.muted else colors.onSoft,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
  )
}
