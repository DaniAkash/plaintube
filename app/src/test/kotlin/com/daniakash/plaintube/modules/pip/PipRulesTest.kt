package com.daniakash.plaintube.modules.pip

import androidx.compose.ui.unit.IntRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PipRulesTest {
  @Test
  fun picksTheWidestWindowThatStays200DpTall() {
    assertEquals(PipAspect.Wide, pipAspectFor(600f))
    assertEquals(PipAspect.Wide, pipAspectFor(411f))
    assertEquals(PipAspect.Wide, pipAspectFor(393f))
    assertEquals(PipAspect.ThreeByTwo, pipAspectFor(384f))
    assertEquals(PipAspect.ThreeByTwo, pipAspectFor(360f))
    assertEquals(PipAspect.Square, pipAspectFor(320f))
    assertNull(pipAspectFor(280f))
  }

  @Test
  fun largestWindowMatchesAndroidsPhoneSizes() {
    assertEquals(213.2f, maxPipHeightDp(411f, PipAspect.Wide.ratio), 0.1f)
    assertEquals(184.5f, maxPipHeightDp(360f, PipAspect.Wide.ratio), 0.1f)
    assertEquals(205f, maxPipHeightDp(360f, PipAspect.ThreeByTwo.ratio), 0.1f)
    assertEquals(225f, maxPipHeightDp(320f, PipAspect.Square.ratio), 0.1f)
  }

  @Test
  fun settingOffMeansLeavingTheAppNeverOpensAWindow() {
    assertFalse(pipPlan(settingOn = false, shortestEdgeDp = 411f, playing = true, hasNext = true).autoEnter)
  }

  @Test
  fun onlyAPlayingVideoMovesToTheWindow() {
    assertTrue(pipPlan(settingOn = true, shortestEdgeDp = 411f, playing = true, hasNext = false).autoEnter)
    assertFalse(pipPlan(settingOn = true, shortestEdgeDp = 411f, playing = false, hasNext = false).autoEnter)
  }

  @Test
  fun noWindowWhereNoShapeFits() {
    val plan = pipPlan(settingOn = true, shortestEdgeDp = 280f, playing = true, hasNext = true)
    assertFalse(plan.autoEnter)
    assertNull(plan.aspect)
  }

  @Test
  fun aWindowUnder200DpHidesThePlayerAndOffersNoPlay() {
    assertFalse(windowFitsPlayer(widthDp = 228, heightDp = 128))
    assertTrue(windowFitsPlayer(widthDp = 356, heightDp = 200))
    assertTrue(windowFitsPlayer(widthDp = 411, heightDp = 891))
    val small = pipPlan(settingOn = true, shortestEdgeDp = 411f, playing = false, hasNext = true, windowFits = false)
    assertFalse(small.canPlay)
  }

  @Test
  fun windowGrowsOutOfTheMiddleOfThePlayer() {
    val player = IntRect(0, 300, 1080, 908)
    assertEquals(IntRect(84, 300, 996, 908), pipSourceHint(player, PipAspect.ThreeByTwo))
    assertEquals(IntRect(0, 300, 1080, 907), pipSourceHint(player, PipAspect.Wide))
    assertEquals(IntRect(236, 300, 844, 908), pipSourceHint(player, PipAspect.Square))
  }
}
