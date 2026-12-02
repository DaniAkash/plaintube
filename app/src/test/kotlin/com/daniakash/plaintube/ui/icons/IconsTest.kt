package com.daniakash.plaintube.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconsTest {
  private val all =
    listOf(
      LucideHome,
      LucideFolder,
      LucideListPlay,
      LucideLibrary,
      LucideSearch,
      LucideSettings,
      LucideSun,
      LucideMoon,
      LucideChevronLeft,
      LucideChevronDown,
      LucideChevronUp,
      LucideChevronRight,
      LucidePlus,
      LucideCheck,
      LucideInfo,
      LucidePictureInPicture,
      LucideScale,
      LucideRotateCcw,
      LucideX,
      LucideMoreVertical,
      LucidePlay,
      LucidePause,
      LucideSkipForward,
      LucideSkipBack,
      LucideShuffle,
      LucideClock,
      LucideFileText,
      LucideLock,
      LucideBan,
      LucidePencil,
      LucideTrash,
      LucideUser,
      LucideDownload,
      LucideExternalLink,
      LucideHistory,
      LucideListPlus,
      LucideGripVertical,
    )

  @Test
  fun everyIconIsA24GridWithTwoUnitRoundStrokes() {
    all.forEach { icon ->
      assertEquals(24f, icon.viewportWidth)
      val paths = icon.root.toList().filterIsInstance<VectorPath>()
      assertTrue("${icon.name} has no paths", paths.isNotEmpty())
      paths.forEach { assertEquals(2f, it.strokeLineWidth) }
    }
  }

  @Test
  fun onlyTransportIconsAreFilled() {
    listOf(LucidePlay, LucidePause, LucideSkipForward, LucideSkipBack).forEach { icon ->
      icon.root.toList().filterIsInstance<VectorPath>().forEach { assertEquals(SolidColor(Color.Black), it.fill) }
    }
    LucideFolder.root.toList().filterIsInstance<VectorPath>().forEach { assertNull(it.fill) }
  }

  @Test
  fun brandMarkTakesItsColoursFromTheTheme() {
    val mark = brandMark(back = Color.Red, front = Color.Green, dot = Color.Blue)
    val fills = mark.root.toList().filterIsInstance<VectorPath>().map { it.fill }
    assertEquals(
      listOf(SolidColor(Color.Red), SolidColor(Color.Green), SolidColor(Color.White), SolidColor(Color.Blue)),
      fills,
    )
  }
}
