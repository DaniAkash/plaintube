package com.daniakash.plaintube.modules.pip

import androidx.compose.ui.unit.IntRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PipRulesTest {
  @Test
  fun settingOffMeansLeavingTheAppNeverOpensAWindow() {
    assertFalse(pipPlan(settingOn = false, playing = true, hasNext = true).autoEnter)
  }

  @Test
  fun onlyAPlayingVideoMovesToTheWindow() {
    assertTrue(pipPlan(settingOn = true, playing = true, hasNext = false).autoEnter)
    assertFalse(pipPlan(settingOn = true, playing = false, hasNext = false).autoEnter)
  }

  @Test
  fun windowGrowsOutOfTheMiddleOfThePlayerAt16By9() {
    assertEquals(IntRect(0, 300, 1080, 907), pipSourceHint(IntRect(0, 300, 1080, 908)))
    assertEquals(IntRect(0, 382, 1080, 989), pipSourceHint(IntRect(0, 300, 1080, 1072)))
    assertEquals(IntRect(234, 0, 1846, 907), pipSourceHint(IntRect(0, 0, 2080, 907)))
  }
}
