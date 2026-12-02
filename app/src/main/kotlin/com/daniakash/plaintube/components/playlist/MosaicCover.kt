package com.daniakash.plaintube.components.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.thumbnailUrl
import com.daniakash.plaintube.ui.motion.PerspectiveThumb
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1
import com.daniakash.plaintube.ui.theme.shadowS3

private const val COVER_ASPECT = 16f / 9f
private const val LARGE_TILT_X = 10f
private const val LARGE_TILT_Y = -12f

/** Sizes of a cover: a list-row thumbnail or the large tilted cover at the top of a playlist. */
private data class CoverSize(val corner: Dp, val inset: Dp, val gap: Dp, val cell: Dp)

private val Small = CoverSize(corner = 11.dp, inset = 3.dp, gap = 2.dp, cell = 7.dp)
private val Large = CoverSize(corner = 20.dp, inset = 6.dp, gap = 5.dp, cell = 12.dp)

/**
 * A playlist's cover: up to four of its thumbnails, each shown whole and unaltered, on a soft frame. The large cover
 * tilts as a flat card; nothing is drawn over the thumbnails.
 */
@Composable
fun MosaicCover(videoIds: List<String>, modifier: Modifier = Modifier, large: Boolean = false) {
  val colors = plainTubeColors
  val size = if (large) Large else Small
  val frame = RoundedCornerShape(size.corner)
  val tilt =
    if (large) {
      Modifier.graphicsLayer {
        rotationX = LARGE_TILT_X
        rotationY = LARGE_TILT_Y
        cameraDistance = cameraDistanceFor(PerspectiveThumb)
      }
    } else {
      Modifier
    }
  val slots = mosaicSlots(videoIds)
  Box(
    modifier
      .clearAndSetSemantics {}
      .then(tilt)
      .aspectRatio(COVER_ASPECT)
      .then(if (large) Modifier.shadowS3(frame, colors) else Modifier.shadowS1(frame, colors))
      .background(colors.primarySoft, frame)
      .padding(size.inset),
  ) {
    if (slots.size == 1) {
      Cell(slots.single(), size, Modifier.fillMaxSize())
    } else {
      Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(size.gap)) {
        slots.chunked(2).forEach { pair ->
          Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(size.gap)) {
            pair.forEach { id -> Cell(id, size, Modifier.weight(1f).fillMaxSize()) }
          }
        }
      }
    }
  }
}

@Composable
private fun Cell(videoId: String?, size: CoverSize, modifier: Modifier) {
  val shape = RoundedCornerShape(size.cell)
  Box(modifier.clip(shape).background(plainTubeColors.surface3, shape)) {
    if (videoId != null) {
      AsyncImage(
        model = thumbnailUrl(videoId, ThumbQuality.Medium),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}
