package com.daniakash.plaintube.components.attribution

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.R
import com.daniakash.plaintube.modules.handoff.openInYouTube
import com.daniakash.plaintube.ui.theme.plainTubeColors

const val YOUTUBE_HOME = "https://www.youtube.com"

/** YouTube's brand rules: a logo is never shown less than 100 px tall on screen. */
private const val BRAND_MIN_PX = 100f

private const val LOGO_ASPECT = 493f / 62f

private val Shape = RoundedCornerShape(10.dp)

@Composable private fun brandPx(px: Float): Dp = with(LocalDensity.current) { px.toDp() }

/**
 * YouTube's official "developed with YouTube" logo, in About only. It is drawn in one colour, which the branding
 * guidelines allow, and opens YouTube.
 */
@Composable
fun DevelopedWithYouTube(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  Image(
    painterResource(R.drawable.developed_with_youtube),
    contentDescription = null,
    colorFilter = ColorFilter.tint(plainTubeColors.text),
    contentScale = ContentScale.FillHeight,
    modifier =
      modifier
        .clip(Shape)
        .clearAndSetSemantics {
          contentDescription = "developed with YouTube, opens YouTube"
          role = Role.Button
          onClick { true.also { openInYouTube(context, YOUTUBE_HOME) } }
        }
        .clickable { openInYouTube(context, YOUTUBE_HOME) }
        .padding(8.dp)
        .height(brandPx(BRAND_MIN_PX))
        .aspectRatio(LOGO_ASPECT),
  )
}
