package com.daniakash.plaintube.screens.sort

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.motion.PerspectiveSortDeck
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.motion.sortSettle
import com.daniakash.plaintube.ui.theme.FolderColor
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val CardShape = RoundedCornerShape(24.dp)
private val ThumbShape = RoundedCornerShape(10.dp)
private val DepthScale = listOf(1f, 0.947f, 0.9f)
private val DepthDrop = listOf(0.dp, (-26).dp, (-50).dp)
private val DepthAlpha = listOf(1f, 0.75f, 0.45f)
private val BottomEdge = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)
private const val DECK_SIZE = 3
private const val THUMBS = 2
private const val THUMB_ASPECT = 16f / 9f

/** Where the top card is in its flight: [fly] toward a folder, or [skip] off to the left; both run 0 to 1. */
data class Flight(val fly: Float, val skip: Float, val dx: Float, val dy: Float)

/** Moves the top card along its flight: shrinking and tipping into a folder, or turning away to the left. */
fun GraphicsLayerScope.flightPose(f: Flight) {
  translationX = f.dx * f.fly - SKIP_DISTANCE.toPx() * f.skip
  translationY = f.dy * f.fly
  val s = lerp(1f, FLY_SCALE, f.fly)
  scaleX = s
  scaleY = s
  rotationX = FLY_TILT * f.fly
  rotationZ = f.dx / density / FLY_TURN * f.fly
  rotationY = SKIP_TURN * f.skip
  alpha = lerp(1f, FLY_ALPHA, f.fly) * (1f - f.skip)
  cameraDistance = cameraDistanceFor(PerspectiveSortDeck)
}

private val SKIP_DISTANCE = 260.dp
private const val FLY_SCALE = 0.18f
private const val FLY_TILT = 34f
private const val FLY_TURN = 24f
private const val FLY_ALPHA = 0.2f
private const val SKIP_TURN = -40f

/** Up to three cards; the ones behind sit smaller, higher and fainter, and move up as the deck advances. */
@Composable
fun SortDeck(
  queue: List<CreatorEntity>,
  topVideos: List<VideoEntity>,
  flight: Flight,
  modifier: Modifier = Modifier,
) {
  Box(modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
    queue.take(DECK_SIZE).forEachIndexed { depth, creator ->
      key(creator.id) {
        val scale by animateFloatAsState(DepthScale[depth], sortSettle(), label = "deckScale")
        val drop by animateFloatAsState(DepthDrop[depth].value, sortSettle(), label = "deckDrop")
        val fade by animateFloatAsState(DepthAlpha[depth], sortSettle(), label = "deckAlpha")
        val top = depth == 0
        SortCard(
          creator,
          if (top) topVideos else emptyList(),
          Modifier.zIndex(-depth.toFloat())
            .then(if (top) Modifier else Modifier.clearAndSetSemantics {})
            .graphicsLayer {
              transformOrigin = BottomEdge
              scaleX = scale
              scaleY = scale
              translationY = drop.dp.toPx()
              alpha = fade
              if (top) flightPose(flight)
            },
        )
      }
    }
  }
}

@Composable
private fun SortCard(creator: CreatorEntity, videos: List<VideoEntity>, modifier: Modifier) {
  val colors = plainTubeColors
  Column(
    modifier
      .fillMaxSize()
      .shadow(elevation = 14.dp, shape = CardShape)
      .background(colors.surface, CardShape)
      .padding(14.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
      val color = FolderColor.entries.firstOrNull { it.name == creator.color } ?: FolderColor.Sky
      CreatorCoin(creator.name, colors.folders.getValue(color), size = 66.dp)
      Column {
        Text(
          creator.name,
          style = displayStyle(weight = 700, size = 21f, lineHeight = 1.1f, tracking = 0.sp),
          color = colors.text,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(plural(videos.size, "recent video"), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
      }
    }
    if (videos.isEmpty()) {
      Text(
        "Videos load from the public feed once you are online.",
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
        color = colors.muted,
        modifier = Modifier.padding(top = 14.dp),
      )
    } else {
      Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        videos.take(THUMBS).forEach { VideoPeek(it, Modifier.weight(1f)) }
        if (videos.size == 1) Box(Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun VideoPeek(video: VideoEntity, modifier: Modifier) {
  val colors = plainTubeColors
  Column(modifier) {
    Box(Modifier.fillMaxWidth().aspectRatio(THUMB_ASPECT).background(colors.surface3, ThumbShape))
    Text(
      video.title.ifBlank { "Untitled video" },
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
      color = colors.muted,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = 7.dp),
    )
  }
}
