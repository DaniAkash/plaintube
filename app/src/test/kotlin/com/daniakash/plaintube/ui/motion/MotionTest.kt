package com.daniakash.plaintube.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
  private val tolerance = 0.002f

  @Test
  fun everyEaseStartsAtZeroAndEndsAtOne() {
    listOf(EaseStandard, Power2In, Power2Out, Power3Out, SineInOut, BackOut14, BackOut24, BounceOut).forEach {
      assertEquals(0f, it.transform(0f), tolerance)
      assertEquals(1f, it.transform(1f), tolerance)
    }
  }

  @Test
  fun cssEaseMatchesTheBrowserCurve() {
    assertEquals(0.3967f, EaseStandard.transform(0.1f), tolerance)
    assertEquals(0.7673f, EaseStandard.transform(0.25f), tolerance)
    assertEquals(0.9461f, EaseStandard.transform(0.5f), tolerance)
    assertEquals(0.9911f, EaseStandard.transform(0.75f), tolerance)
  }

  @Test
  fun gsapPowerEasesMatchTheirFormulas() {
    assertEquals(0.125f, Power2In.transform(0.5f), tolerance)
    assertEquals(0.875f, Power2Out.transform(0.5f), tolerance)
    assertEquals(0.9375f, Power3Out.transform(0.5f), tolerance)
    assertEquals(0.5f, SineInOut.transform(0.5f), tolerance)
  }

  @Test
  fun backOutOvershootsThenSettles() {
    val peak = (1..99).maxOf { BackOut14.transform(it / 100f) }
    assertTrue(peak > 1.05f)
    assertEquals(1.0625f, backOut(1.5f).transform(0.5f), tolerance)
  }

  @Test
  fun bounceOutLandsOnPennerSamples() {
    assertEquals(0.765625f, BounceOut.transform(0.5f), tolerance)
    assertEquals(0.75f, BounceOut.transform(1.5f / 2.75f), tolerance)
    assertEquals(1f, BounceOut.transform(2f / 2.75f), tolerance)
  }

  @Test
  fun approachIsFrameRateIndependent() {
    val oneSecondAt60 = (1..60).fold(0f) { v, _ -> approach(v, 1f, PARALLAX_RATE, 1f / 60f) }
    val oneSecondAt120 = (1..120).fold(0f) { v, _ -> approach(v, 1f, PARALLAX_RATE, 1f / 120f) }
    assertEquals(oneSecondAt60, oneSecondAt120, 0.0001f)
    val perFrameLerp = (1..60).fold(0f) { v, _ -> v + (1f - v) * 0.06f }
    assertEquals(perFrameLerp, oneSecondAt60, 0.01f)
  }

  @Test
  fun segmentClampsOutsideItsWindow() {
    assertEquals(0f, seg(0.5f, 1f, 2f), tolerance)
    assertEquals(0.5f, seg(2f, 1f, 2f), tolerance)
    assertEquals(1f, seg(5f, 1f, 2f), tolerance)
  }
}
