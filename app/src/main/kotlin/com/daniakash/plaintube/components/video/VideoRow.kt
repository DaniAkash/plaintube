package com.daniakash.plaintube.components.video

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.ui.format.timeAgo
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val RowThumbShape = RoundedCornerShape(12.dp)

/** What a video row shows when its title is not known yet. */
const val UNKNOWN_TITLE = "Title loads when you are online"

/**
 * A video in a list: its still, title, and who made it when. Tapping the row plays it; [trailing] holds the More
 * options button by default, or another action.
 */
@Composable
fun VideoRow(
  row: FeedRow,
  now: Long,
  onPlay: (() -> Unit)?,
  modifier: Modifier = Modifier,
  thumbWidth: Dp = 118.dp,
  lead: (@Composable RowScope.() -> Unit)? = null,
  trailing: @Composable RowScope.() -> Unit = { MoreOptionsButton(row.video.id) },
) {
  val colors = plainTubeColors
  val video = row.video
  val title = video.title.ifBlank { UNKNOWN_TITLE }
  Row(
    modifier.fillMaxWidth().padding(vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    lead?.invoke(this)
    Row(
      Modifier.weight(1f)
        .then(
          if (onPlay != null) Modifier.clickable(role = Role.Button, onClickLabel = "Play $title", onClick = onPlay)
          else Modifier,
        ),
      horizontalArrangement = Arrangement.spacedBy(11.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      VideoThumb(
        video.id,
        ThumbQuality.Medium,
        durationSec = video.durationSec,
        progress = watchProgress(row.positionSec, video.durationSec),
        watched = row.watchedAt != null,
        shape = RowThumbShape,
        modifier = Modifier.width(thumbWidth),
      )
      Column(Modifier.weight(1f)) {
        Text(
          title,
          style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp),
          color = colors.text,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val sub = listOfNotNull(row.creatorName, timeAgo(video.publishedAt, now).ifEmpty { null }).joinToString(", ")
        if (sub.isNotEmpty()) {
          Text(
            sub,
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
          )
        }
      }
    }
    trailing()
  }
}
