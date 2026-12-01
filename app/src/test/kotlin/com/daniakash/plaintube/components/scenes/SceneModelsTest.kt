package com.daniakash.plaintube.components.scenes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneModelsTest {
  private val tolerance = 0.01f

  @Test
  fun flapOpensTowardTheViewerAsTheModelDoes() {
    assertEquals(-5.73f, flapAngle(0f), tolerance)
    assertEquals(-15.53f, flapAngle(0.45f), tolerance)
    assertEquals(-27.5f, flapAngle(1f), tolerance)
  }

  @Test
  fun cardsRiseOnlyWhileOpen() {
    assertEquals(0f, cardRise(0f), tolerance)
    assertTrue(cardRise(0.85f) < cardRise(0.45f))
  }

  @Test
  fun sheenSweepsThenWaitsOffTheCover() {
    assertEquals(-0.6f, sheenOffset(0f), tolerance)
    assertEquals(0.4f, sheenOffset(5f), tolerance)
    assertEquals(-0.6f, sheenOffset(8.5f), tolerance)
    assertTrue(SHEEN_PARKED < sheenOffset(0f))
  }
}
