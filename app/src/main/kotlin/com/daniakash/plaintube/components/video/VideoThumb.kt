package com.daniakash.plaintube.components.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.daniakash.plaintube.ui.format.duration
import com.daniakash.plaintube.ui.theme.BodyFamily
import com.daniakash.plaintube.ui.theme.plainTubeColors

private const val THUMB_ASPECT = 16f / 9f
private val BadgeShape = RoundedCornerShape(7.dp)
private val BarShape = RoundedCornerShape(2.dp)
private val BadgeInk = Color(0xFFFFFFFF)
private val WatchedInk = Color(0xFFF1E8DD)
private val BadgeBg = Color(0xC716110C)
private val BarTrack = Color(0x66FFFFFF)
private val BadgeStyle = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)

/** A video's still at 16:9 with its length, a progress bar or a Watched mark. */
@Composable
fun VideoThumb(
  videoId: String,
  quality: ThumbQuality,
  modifier: Modifier = Modifier,
  durationSec: Int? = null,
  progress: Float? = null,
  watched: Boolean = false,
  shape: Shape = RoundedCornerShape(16.dp),
) {
  val colors = plainTubeColors
  Box(
    modifier
      .fillMaxWidth()
      .aspectRatio(THUMB_ASPECT)
      .shadow(6.dp, shape, ambientColor = colors.shadowFar, spotColor = colors.shadowFar)
      .clip(shape)
      .background(colors.surface3),
  ) {
    AsyncImage(
      model = thumbnailUrl(videoId, quality),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.matchParentSize(),
    )
    durationSec?.takeIf { it > 0 }?.let { Badge(duration(it), BadgeInk, Alignment.BottomEnd) }
    when {
      progress != null -> ProgressLine(progress)
      watched -> Badge("Watched", WatchedInk, Alignment.BottomStart)
    }
  }
}

@Composable
private fun BoxScope.Badge(text: String, ink: Color, alignment: Alignment) {
  Text(
    text,
    style = BadgeStyle,
    color = ink,
    modifier =
      Modifier.align(alignment)
        .padding(7.dp)
        .background(BadgeBg, BadgeShape)
        .padding(horizontal = 6.dp, vertical = 3.dp),
  )
}

@Composable
private fun BoxScope.ProgressLine(progress: Float) {
  Box(
    Modifier.align(Alignment.BottomCenter)
      .padding(start = 8.dp, end = 8.dp, bottom = 4.dp)
      .fillMaxWidth()
      .height(4.dp)
      .clip(BarShape)
      .background(BarTrack),
  ) {
    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(plainTubeColors.primary))
  }
}
