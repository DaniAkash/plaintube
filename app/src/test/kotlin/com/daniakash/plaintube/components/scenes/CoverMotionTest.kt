package com.daniakash.plaintube.components.scenes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoverMotionTest {
  private val tolerance = 0.001f

  @Test
  fun aChangeNamesTheVideoAddedOrRemoved() {
    assertEquals("c" to true, coverChange(listOf("a", "b"), listOf("a", "b", "c")))
    assertEquals("a" to false, coverChange(listOf("a", "b"), listOf("b")))
    assertNull(coverChange(listOf("a", "b"), listOf("b", "a")))
  }

  @Test
  fun addedThumbnailsFlyOntoTheCoverShrinkAndFade() {
    val start = flyerPose(0f, adding = true)
    assertEquals(Vec3(1.9f, 1.3f, 1f), start.at)
    assertEquals(1f, start.alpha, tolerance)
    val landed = flyerPose(0.5f, adding = true)
    assertEquals(Vec3(0f, 0f, 0.3f), landed.at)
    assertEquals(0.4f, landed.scale, tolerance)
    assertEquals(0f, flyerPose(0.58f, adding = true).alpha, tolerance)
  }

  @Test
  fun removedThumbnailsFlyOffToTheBottomLeft() {
    val gone = flyerPose(0.5f, adding = false)
    assertEquals(Vec3(-1.8f, -1.1f, 1f), gone.at)
    assertEquals(-0.6f, gone.turn.z, tolerance)
    assertEquals(0.7f, gone.scale, tolerance)
  }

  @Test
  fun coversShrinkOutOfFocusAndHoldStillUnderReducedMotion() {
    assertEquals(1f, coverScale(1f), tolerance)
    assertEquals(0.78f, coverScale(0f), tolerance)
    listOf(coverSway(1f, 0f, 0f, t = 4f, reduce = true), coverSway(0f, 0.3f, 0.2f, t = 4f, reduce = false)).forEach {
      assertEquals(0f, it.first, tolerance)
      assertEquals(0f, it.second, tolerance)
    }
  }
}
