package com.daniakash.plaintube.components.video

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.ui.format.timeAgo
import com.daniakash.plaintube.ui.motion.pressTilt
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val ThumbShape = RoundedCornerShape(14.dp)

/** A video in a two-column grid: its frame, length, title, and who made it when. */
@Composable
fun VideoTile(video: VideoEntity, creatorName: String?, now: Long, onPlay: () -> Unit, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  val title = video.title.ifBlank { "Title loads when you are online" }
  Column(
    modifier.pressTilt().clickable(role = Role.Button, onClickLabel = "Play $title", onClick = onPlay),
  ) {
    VideoThumb(video.id, ThumbQuality.Medium, durationSec = video.durationSec, shape = ThumbShape)
    Row(Modifier.padding(top = 10.dp)) {
      Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        color = colors.text,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      MoreOptionsButton(video.id, Modifier.padding(start = 2.dp).offset(x = 6.dp, y = (-6).dp))
    }
    Text(
      listOfNotNull(creatorName, timeAgo(video.publishedAt, now).ifEmpty { null }).joinToString(", "),
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
      color = colors.muted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
