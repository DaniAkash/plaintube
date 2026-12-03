package com.daniakash.plaintube.ui.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.theme.plainTubeColors

private const val MARK_VIEWPORT = 32f
private const val GROUND = "M8 0H24A8 8 0 0 1 32 8V24A8 8 0 0 1 24 32H8A8 8 0 0 1 0 24V8A8 8 0 0 1 8 0Z"

// Same geometry as ic_launcher_foreground.xml, scaled to this grid.
private const val SHEET =
  "M9.47 5.12H20.03L25.47 10.56V23.94A2.93 2.93 0 0 1 22.53 26.88H9.47A2.93 2.93 0 0 1 6.53 23.94V8.06A2.93" +
    " 2.93 0 0 1 9.47 5.12ZM19.41 16.2Q20.2 16.65 19.41 17.11L14.14 20.15Q13.35 20.61 13.35 19.69L13.35 13.61" +
    "Q13.35 12.7 14.14 13.15Z"
private const val FOLD = "M20.03 5.12L25.47 10.56H20.88a0.84 0.84 0 0 1 -0.84 -0.84Z"

/** The launcher icon's paper sheet with a play cut through it, tinted from the theme so it follows Material You. */
fun brandMark(ground: Color, fold: Color): ImageVector =
  ImageVector.Builder(
      name = "PlainTubeMark",
      defaultWidth = MARK_VIEWPORT.dp,
      defaultHeight = MARK_VIEWPORT.dp,
      viewportWidth = MARK_VIEWPORT,
      viewportHeight = MARK_VIEWPORT,
    )
    .addPath(pathData = addPathNodes(GROUND), fill = SolidColor(ground))
    .addPath(pathData = addPathNodes(SHEET), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.White))
    .addPath(pathData = addPathNodes(FOLD), fill = SolidColor(fold))
    .build()

@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 28.dp) {
  val colors = plainTubeColors
  Image(
    painter = rememberVectorPainter(brandMark(ground = colors.mark1, fold = colors.mark2)),
    contentDescription = null,
    modifier = modifier.size(size),
  )
}
