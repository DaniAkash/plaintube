package com.daniakash.plaintube.screens.watch

import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.thumbnailUrl

/** How far the player's glow shows below it; it starts 10 dp up, under the player. */
val GLOW_BELOW = 12.dp

private val GlowHeight = 22.dp
private const val GLOW_ALPHA = 0.45f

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
