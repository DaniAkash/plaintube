package com.daniakash.plaintube.components.attribution

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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

/** YouTube's brand rules: a logo or icon is never shown less than 100 px tall on screen. */
private const val BRAND_MIN_PX = 100f

/** The official icon file keeps YouTube's clear space around the mark; the mark is 579 of its 1075 px height. */
private const val ICON_FILE_PER_MARK = 1075f / 579f

private const val ICON_ASPECT = 1255f / 1075f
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

/**
 * The source marker on every screen that lists YouTube videos: YouTube's official icon, unchanged, and a short label.
 * It opens YouTube.
 */
@Composable
fun FromYouTube(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  Row(
    modifier
      .clip(Shape)
      .clearAndSetSemantics {
        contentDescription = "Videos from YouTube. Opens YouTube."
        role = Role.Button
        onClick { true.also { openInYouTube(context, YOUTUBE_HOME) } }
      }
      .clickable { openInYouTube(context, YOUTUBE_HOME) }
      .padding(end = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Image(
      painterResource(R.drawable.youtube_icon),
      contentDescription = null,
      contentScale = ContentScale.FillHeight,
      modifier = Modifier.height(brandPx(BRAND_MIN_PX * ICON_FILE_PER_MARK)).aspectRatio(ICON_ASPECT),
    )
    Text("From YouTube", style = MaterialTheme.typography.labelMedium, color = plainTubeColors.muted)
  }
}
