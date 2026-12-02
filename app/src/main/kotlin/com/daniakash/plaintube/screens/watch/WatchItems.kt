package com.daniakash.plaintube.screens.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.video.LocalQueuePlaces
import com.daniakash.plaintube.components.video.MoreOptionsButton
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.UNKNOWN_TITLE
import com.daniakash.plaintube.components.video.VideoSubtitle
import com.daniakash.plaintube.components.video.VideoThumb
import com.daniakash.plaintube.components.video.watchProgress
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.ui.format.timeAgo
import com.daniakash.plaintube.ui.icons.LucideCheck
import com.daniakash.plaintube.ui.icons.LucidePlus
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val RowThumbShape = RoundedCornerShape(12.dp)
private val NowShape = RoundedCornerShape(14.dp)
private const val MORE_TITLE_SP = 13.5f

/** What a video in a list under the player can do: a tap plays or queues it, and the + adds it or takes it out. */
data class MoreActions(val onPlay: () -> Unit, val onAdd: (String) -> Unit, val onRemove: (String) -> Unit)

/** A video in a channel's or folder's list under the player, with its queue button and menu. */
@Composable
fun MoreItem(
  row: FeedRow,
  now: Long,
  playingNow: Boolean,
  showCreator: Boolean,
  actions: MoreActions,
  modifier: Modifier = Modifier,
) {
  val video = row.video
  val title = video.title.ifBlank { UNKNOWN_TITLE }
  Row(
    modifier.fillMaxWidth().padding(vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Play $title", onClick = actions.onPlay),
      horizontalArrangement = Arrangement.spacedBy(11.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val ring = if (playingNow) Modifier.border(2.5.dp, plainTubeColors.primary, NowShape).padding(3.dp) else Modifier
      Box(ring) {
        VideoThumb(
          video.id,
          ThumbQuality.Medium,
          durationSec = video.durationSec,
          progress = watchProgress(row.positionSec, video.durationSec),
          watched = row.watchedAt != null && !playingNow,
          shape = RowThumbShape,
          modifier = Modifier.width(118.dp),
        )
      }
      Column(Modifier.weight(1f)) {
        ItemTitle(title, MORE_TITLE_SP)
        VideoSubtitle(
          video.id,
          listOfNotNull(row.creatorName.takeIf { showCreator }, timeAgo(video.publishedAt, now).ifEmpty { null })
            .joinToString(", "),
          Modifier.padding(top = 3.dp),
          now = "Playing now".takeIf { playingNow },
        )
      }
    }
    if (!playingNow) QueueButton(video.id, title, actions)
    MoreOptionsButton(video.id)
  }
}

/** Adds a video to the end of the queue; once it waits there, a check that takes it out again. */
@Composable
private fun QueueButton(videoId: String, title: String, actions: MoreActions) {
  val colors = plainTubeColors
  val places = LocalQueuePlaces.current
  val waits by remember(places, videoId) { derivedStateOf { places.value?.waits(videoId) == true } }
  val look =
    if (waits) Modifier.background(colors.primary, CircleShape)
    else
      Modifier.shadowS1(CircleShape, colors)
        .background(colors.surface, CircleShape)
        .border(1.dp, colors.line, CircleShape)
  Box(
    Modifier.size(36.dp)
      .then(look)
      .clip(CircleShape)
      .clickable(role = Role.Button) { if (waits) actions.onRemove(videoId) else actions.onAdd(videoId) }
      .semantics { contentDescription = if (waits) "Remove from queue: $title" else "Add to queue: $title" },
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      if (waits) LucideCheck else LucidePlus,
      contentDescription = null,
      tint = if (waits) colors.primaryInk else colors.text,
      modifier = Modifier.size(18.dp),
    )
  }
}

@Composable
internal fun ItemTitle(title: String, size: Float, color: Color = plainTubeColors.text) {
  Text(
    title,
    style = MaterialTheme.typography.labelMedium.copy(fontSize = size.sp),
    color = color,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
  )
}
