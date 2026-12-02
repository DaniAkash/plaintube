package com.daniakash.plaintube.screens.watch

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.VideoThumb
import com.daniakash.plaintube.components.video.thumbnailUrl
import com.daniakash.plaintube.components.video.watchProgress
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.ui.format.timeAgo
import com.daniakash.plaintube.ui.icons.LucidePlus
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

/** How far the player's glow shows below it; it starts 10 dp up, under the player. */
val GLOW_BELOW = 12.dp

private val GlowHeight = 22.dp
private const val GLOW_ALPHA = 0.45f
private val RowThumbShape = RoundedCornerShape(12.dp)
private val NowShape = RoundedCornerShape(14.dp)

/**
 * A blurred strip of the video's still under the player. It sits behind the player and only shows below it; nothing is
 * drawn over YouTube's player.
 */
@Composable
fun PlayerGlow(videoId: String, modifier: Modifier = Modifier) {
  val blur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(14.dp) else Modifier
  AsyncImage(
    model = thumbnailUrl(videoId, ThumbQuality.Medium),
    contentDescription = null,
    contentScale = ContentScale.Crop,
    modifier = modifier.fillMaxWidth().height(GlowHeight).alpha(GLOW_ALPHA).then(blur),
  )
}

/** A video in the list under the player; [onPlayNext] adds the + button that queues it. */
@Composable
fun MoreItem(row: FeedRow, now: Long, playingNow: Boolean, onPlay: () -> Unit, onPlayNext: (() -> Unit)?) {
  val colors = plainTubeColors
  val video = row.video
  Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Row(
      Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Play ${video.title}", onClick = onPlay),
      horizontalArrangement = Arrangement.spacedBy(11.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val ring = if (playingNow) Modifier.border(2.5.dp, colors.primary, NowShape).padding(3.dp) else Modifier
      Box(ring) {
        VideoThumb(
          video.id,
          ThumbQuality.Medium,
          durationSec = video.durationSec,
          progress = watchProgress(row.positionSec, video.durationSec),
          shape = RowThumbShape,
          modifier = Modifier.width(118.dp),
        )
      }
      Column(Modifier.weight(1f)) {
        Text(
          video.title,
          style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          if (playingNow) "Playing now"
          else listOfNotNull(row.creatorName, timeAgo(video.publishedAt, now).ifEmpty { null }).joinToString(", "),
          style = MaterialTheme.typography.bodySmall,
          color = colors.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(top = 3.dp),
        )
      }
    }
    if (onPlayNext != null) {
      Box(
        Modifier.padding(start = 8.dp)
          .size(36.dp)
          .shadowS1(CircleShape, colors)
          .background(colors.surface, CircleShape)
          .clip(CircleShape)
          .border(1.dp, colors.line, CircleShape)
          .clickable(role = Role.Button, onClick = onPlayNext)
          .semantics { contentDescription = "Play next" },
        contentAlignment = Alignment.Center,
      ) {
        Icon(LucidePlus, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp))
      }
    }
  }
}
