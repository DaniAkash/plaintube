package com.daniakash.plaintube.components.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.daniakash.plaintube.modules.playback.playerHeightDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerFrameTest {
  // Frames in dp, as on a phone at density 1: the watch slot under the status bar, the dock slot above the tabs.
  private fun slot(left: Float, top: Float, width: Float) = Rect(Offset(left, top), Size(width, playerHeightDp(width)))

  private val stepsThroughBackOut = listOf(0f, 0.1f, 0.25f, 0.5f, 0.75f, 0.9f, 1f, 1.05f, 1.1f, 1.08f, 1f)

  @Test
  fun theDockedPlayerIsNeverSmallerThan200dpOnA360dpPhone() {
    val watch = slot(0f, 24f, 360f)
    val dock = slot(6f, 560f, 348f)
    assertEquals(200f, dock.height)

    stepsThroughBackOut.forEach { p ->
      val frame = playerFrame(watch, dock, p, minPx = 200f)
      assertTrue("width at $p is ${frame.width}", frame.width >= 200f)
      assertTrue("height at $p is ${frame.height}", frame.height >= 200f)
    }
  }

  @Test
  fun aWidePhoneDocksAtFullWidthLessTwelveAt16By9() {
    val watch = slot(0f, 24f, 411f)
    val dock = slot(6f, 600f, 399f)

    assertEquals(watch, playerFrame(watch, dock, 0f, minPx = 200f))
    assertEquals(dock, playerFrame(watch, dock, 1f, minPx = 200f))
    val mid = playerFrame(watch, dock, 0.5f, minPx = 200f)
    assertEquals(405f, mid.width)
    assertEquals(312f, mid.top)
    stepsThroughBackOut.forEach { p -> assertTrue(playerFrame(watch, dock, p, 200f).height >= 200f) }
  }
}
