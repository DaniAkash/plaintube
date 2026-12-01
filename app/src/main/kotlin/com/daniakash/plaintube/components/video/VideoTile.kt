package com.daniakash.plaintube.components.video

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.ui.format.duration
import com.daniakash.plaintube.ui.format.timeAgo
import com.daniakash.plaintube.ui.theme.MonoStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val ThumbShape = RoundedCornerShape(14.dp)
private val BadgeShape = RoundedCornerShape(6.dp)
private const val THUMB_ASPECT = 16f / 9f

/** A video in a two-column grid: its frame, length, title, and who made it when. */
@Composable
fun VideoTile(video: VideoEntity, creatorName: String?, now: Long, onPlay: () -> Unit, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  val title = video.title.ifBlank { "Title loads when you are online" }
  Column(modifier.clickable(role = Role.Button, onClickLabel = "Play $title", onClick = onPlay)) {
    Box(Modifier.fillMaxWidth().aspectRatio(THUMB_ASPECT).background(colors.surface3, ThumbShape)) {
      video.durationSec?.let {
        Text(
          duration(it),
          style = MonoStyle.copy(fontSize = 11.sp),
          color = colors.toastFg,
          modifier =
            Modifier.align(Alignment.BottomEnd)
              .padding(6.dp)
              .background(colors.toastBg.copy(alpha = 0.8f), BadgeShape)
              .padding(horizontal = 5.dp, vertical = 1.dp),
        )
      }
    }
    Text(
      title,
      style = MaterialTheme.typography.labelMedium,
      color = colors.text,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = 10.dp),
    )
    Text(
      listOfNotNull(creatorName, timeAgo(video.publishedAt, now).ifEmpty { null }).joinToString(", "),
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
      color = colors.muted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
