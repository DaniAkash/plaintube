package com.daniakash.plaintube.components.attribution

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.modules.handoff.openInYouTube
import com.daniakash.plaintube.ui.theme.BodyFamily
import com.daniakash.plaintube.ui.theme.plainTubeColors

const val YOUTUBE_HOME = "https://www.youtube.com"

private val Shape = RoundedCornerShape(10.dp)
private val Style = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
private const val DASH = 6f
private const val GAP = 4f

/**
 * Credit to YouTube on every screen that shows its content: plain text that opens YouTube. A stand-in for YouTube's
 * official "developed with YouTube" asset, never a drawing of the logo and never the loudest thing on screen.
 */
@Composable
fun DevelopedWithYouTube(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val colors = plainTubeColors
  Text(
    "developed with YouTube",
    style = Style,
    color = colors.muted,
    modifier =
      modifier
        .clip(Shape)
        .drawBehind {
          val stroke = 1.5.dp.toPx()
          drawRoundRect(
            color = colors.line2,
            cornerRadius = CornerRadius(10.dp.toPx()),
            style =
              Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH * stroke, GAP * stroke))),
          )
        }
        .clickable(role = Role.Button) { openInYouTube(context, YOUTUBE_HOME) }
        .semantics { contentDescription = "developed with YouTube, opens YouTube" }
        .padding(horizontal = 11.dp, vertical = 7.dp),
  )
}
