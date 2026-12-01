package com.daniakash.plaintube.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val ZIP_WIDTH = 72f
private const val ZIP_HEIGHT = 64f

/** The little cardboard box drawn on the file picker. */
val ZipArt: ImageVector by lazy {
  listOf(
      "M8 16 36 4l28 12v32L36 60 8 48z" to Color(0xFFC9952B),
      "M8 16 36 28v32L8 48z" to Color(0xFFFFD45C),
      "M64 16 36 28v32l28-12z" to Color(0xFFF5B83A),
      "M8 16 36 4l28 12-28 12z" to Color(0xFFFFE49A),
      "m20 22 16 7v8l-16-7z" to Color(0xFF2A211B),
    )
    .fold(
      ImageVector.Builder(
        name = "ZipArt",
        defaultWidth = ZIP_WIDTH.dp,
        defaultHeight = ZIP_HEIGHT.dp,
        viewportWidth = ZIP_WIDTH,
        viewportHeight = ZIP_HEIGHT,
      ),
    ) { builder, (path, color) ->
      builder.addPath(pathData = addPathNodes(path), fill = SolidColor(color))
    }
    .build()
}
