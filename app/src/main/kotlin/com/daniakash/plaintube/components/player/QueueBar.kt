package com.daniakash.plaintube.components.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.ui.icons.LucideChevronUp
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS3

private val BarShape = RoundedCornerShape(18.dp)

/**
 * The slim bar above the tabs that keeps a queue while the player is closed, also after a restart: where the queue
 * stopped ([place]) and the [title] there. Only [onPlay] starts the player; the rest opens the queue.
 */
@Composable
fun QueueBar(
  place: String,
  title: String,
  slot: MutableState<Rect?>,
  onPlay: () -> Unit,
  onOpenQueue: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = plainTubeColors
  Row(
    modifier
      .fillMaxWidth()
      .padding(start = 6.dp, end = 6.dp, top = 6.dp)
      .playerSlot(slot)
      .shadowS3(BarShape, colors)
      .background(colors.surface, BarShape)
      .defaultMinSize(minHeight = 54.dp)
      .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Open queue", onClick = onOpenQueue)) {
      Text(
        "Queue, $place",
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        title,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
        color = colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    PlainIconButton(LucidePlay, "Play $title", onPlay, bare = true)
    PlainIconButton(LucideChevronUp, "Open queue", onOpenQueue, bare = true)
  }
}
