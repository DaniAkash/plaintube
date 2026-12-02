package com.daniakash.plaintube.ui.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.theme.plainTubeColors

private const val MARK_VIEWPORT = 32f
private const val BACK =
  "M3 9.5C3 7.6 4.6 6 6.5 6h6.3c1 0 1.9.4 2.6 1.1L17 8.7h8.5c1.9 0 3.5 1.6 3.5 3.5V23c0 1.9-1.6 3.5-3.5 3.5h-19C4.6 " +
    "26.5 3 24.9 3 23z"
private const val FRONT = "M3 13.5c0-1.1.9-2 2-2h22c1.1 0 2 .9 2 2V23c0 1.9-1.6 3.5-3.5 3.5h-19C4.6 26.5 3 24.9 3 23z"
private const val PLAY = "M13.3 16.2v6.6c0 .5.5.8 1 .5l5.4-3.3c.4-.3.4-.8 0-1.1l-5.4-3.2c-.5-.3-1 0-1 .5z"
private const val DOT = "M22.3 9a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0-6.4 0"

/** The folder-with-a-play-button mark, tinted from the current theme so it follows Material You. */
fun brandMark(back: Color, front: Color, dot: Color): ImageVector =
  ImageVector.Builder(
      name = "PlainTubeMark",
      defaultWidth = MARK_VIEWPORT.dp,
      defaultHeight = MARK_VIEWPORT.dp,
      viewportWidth = MARK_VIEWPORT,
      viewportHeight = MARK_VIEWPORT,
    )
    .addPath(pathData = addPathNodes(BACK), fill = SolidColor(back))
    .addPath(pathData = addPathNodes(FRONT), fill = SolidColor(front))
    .addPath(pathData = addPathNodes(PLAY), fill = SolidColor(Color.White))
    .addPath(pathData = addPathNodes(DOT), fill = SolidColor(dot))
    .build()

@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 28.dp) {
  val colors = plainTubeColors
  Image(
    painter = rememberVectorPainter(brandMark(colors.mark1, colors.mark2, colors.markDot)),
    contentDescription = null,
    modifier = modifier.size(size),
  )
}
