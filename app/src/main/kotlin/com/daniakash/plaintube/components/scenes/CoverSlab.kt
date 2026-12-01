package com.daniakash.plaintube.components.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.daniakash.plaintube.components.playlist.mosaicSlots
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.thumbnailUrl
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.theme.BodyFamily
import com.daniakash.plaintube.ui.theme.plainTubeColors

private const val FACE_W = 2.2f
private const val FACE_H = FACE_W * 9f / 16f
private const val PAD = 0.06f
private const val GAP = 0.045f
private const val RADIUS = 0.14f
private const val TILE_RADIUS = 0.075f
private const val PILL_HEIGHT = 0.21f
private const val PILL_INSET = 0.08f
private const val PILL_SIDE = 0.4f
private const val PILL_GAP = 0.18f
private const val PILL_ICON = 0.42f
private const val PILL_TEXT = 0.44f
private const val SLAB_W = FACE_W + PAD * 2
private const val SLAB_H = FACE_H + PAD * 2
private const val EDGE_SHADE = 0.22f
private val EdgeDepth = 4.dp

private const val SHEEN_START = 196f / 512f
private const val SHEEN_END = 316f / 512f
private const val SHEEN_REPEAT = 2f
private const val SHEEN_EDGE_IN = 0.42f
private const val SHEEN_PEAK = 0.5f
private const val SHEEN_EDGE_OUT = 0.58f
private const val SHEEN_PEAK_ALPHA = 0.9f
private const val SHEEN_SPEED = 0.2f
private const val SHEEN_LOOP = 1.7f
private const val SHEEN_LEAD = 0.6f

/** Where the sheen sits off the cover's right edge when it is parked (reduced motion). */
const val SHEEN_PARKED = -1f

/** The sheen's place across a focused cover at scene time [t]: it sweeps across, then waits off the edge. */
fun sheenOffset(t: Float): Float = (t * SHEEN_SPEED) % SHEEN_LOOP - SHEEN_LEAD

/** The slab's width over its height, frame included. */
const val COVER_SLAB_ASPECT = SLAB_W / SLAB_H

/**
 * A playlist cover as a slab for the scenes: up to four whole thumbnails on a frame in the container colour, a darker
 * depth edge below, the count pill under the corner, and a sheen ([sheen] offset, [sheenAlpha] strength) that crosses
 * only the frame. Thumbnails sit on opaque cells drawn after the sheen, so nothing is ever drawn over a thumbnail.
 */
@Composable
fun CoverSlab(
  videoIds: List<String>,
  count: Int,
  modifier: Modifier = Modifier,
  sheen: () -> Float = { SHEEN_PARKED },
  sheenAlpha: () -> Float = { 0f },
) {
  val container = MaterialTheme.colorScheme.primaryContainer
  BoxWithConstraints(modifier.clearAndSetSemantics {}.aspectRatio(COVER_SLAB_ASPECT)) {
    val unit = maxWidth / SLAB_W
    val shape = RoundedCornerShape(unit * RADIUS)
    Box(
      Modifier.matchParentSize().offset(y = EdgeDepth).background(lerp(container, Color.Black, EDGE_SHADE), shape),
    )
    Box(
      Modifier.matchParentSize()
        .drawBehind {
          val corner = CornerRadius((unit * RADIUS).toPx())
          drawRoundRect(container, cornerRadius = corner)
          clipPath(Path().apply { addRoundRect(RoundRect(size.toRect(), corner)) }) { drawSheen(sheen(), sheenAlpha()) }
        }
        .padding(unit * PAD),
    ) {
      Tiles(videoIds, unit)
    }
    CountPill(count, unit, Modifier.align(Alignment.BottomEnd))
  }
}

private fun DrawScope.drawSheen(offset: Float, alpha: Float) {
  if (alpha <= 0f) return
  val span = size.width * SHEEN_REPEAT
  drawRect(
    Brush.linearGradient(
      0f to Color.Transparent,
      SHEEN_EDGE_IN to Color.Transparent,
      SHEEN_PEAK to Color.White.copy(alpha = SHEEN_PEAK_ALPHA),
      SHEEN_EDGE_OUT to Color.Transparent,
      1f to Color.Transparent,
      start = Offset((SHEEN_START - offset) * span, size.height),
      end = Offset((SHEEN_END - offset) * span, 0f),
    ),
    alpha = alpha,
    blendMode = BlendMode.Plus,
  )
}

@Composable
private fun Tiles(videoIds: List<String>, unit: Dp) {
  val slots = mosaicSlots(videoIds)
  val gap = unit * GAP
  if (slots.size == 1) {
    Tile(slots.single(), unit, Modifier.fillMaxSize())
    return
  }
  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
    slots.chunked(2).forEach { pair ->
      Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
        pair.forEach { id -> Tile(id, unit, Modifier.weight(1f).fillMaxSize()) }
      }
    }
  }
}

@Composable
private fun Tile(videoId: String?, unit: Dp, modifier: Modifier) {
  val shape = RoundedCornerShape(unit * TILE_RADIUS)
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

@Composable
private fun CountPill(count: Int, unit: Dp, modifier: Modifier) {
  val colors = plainTubeColors
  val height = unit * PILL_HEIGHT
  Row(
    modifier
      .offset(x = -(unit * PILL_INSET), y = height - unit * PAD)
      .height(height)
      .background(colors.primary, RoundedCornerShape(height / 2))
      .padding(horizontal = height * PILL_SIDE),
    horizontalArrangement = Arrangement.spacedBy(height * PILL_GAP),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (count > 0) Icon(LucidePlay, null, tint = colors.primaryInk, modifier = Modifier.size(height * PILL_ICON))
    Text(
      if (count > 0) plural(count, "video") else "No videos yet",
      color = colors.primaryInk,
      fontFamily = BodyFamily,
      fontWeight = FontWeight.Bold,
      fontSize = (height.value * PILL_TEXT).sp,
      maxLines = 1,
    )
  }
}
