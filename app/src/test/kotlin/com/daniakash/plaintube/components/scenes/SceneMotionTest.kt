package com.daniakash.plaintube.components.scenes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneMotionTest {
  private val tolerance = 0.001f
  private val shelf = CarouselCurve(spacing = 1.2f, depth = 0.85f, turn = 0.62f)

  @Test
  fun heroFoldersRestUnderReducedMotion() {
    listOf(0f, 1.3f, 7.9f).forEach { t ->
      assertEquals(0.45f, heroOpen(t, 2, reduce = true), tolerance)
      assertEquals(0f, heroBob(t, 1, reduce = true), tolerance)
    }
    assertTrue(heroOpen(2f, 0, reduce = false) != 0.45f)
  }

  @Test
  fun heroFoldersBreatheWithinTheirRange() {
    (0..200).map { heroOpen(it / 10f, it % 3, reduce = false) }.forEach { assertTrue(it in 0.23f..0.67f) }
  }

  @Test
  fun carouselFocusIsInFrontAndNeighboursFanOut() {
    assertEquals(CarouselPose(0f, 0f, 0f, shown = true), shelf.poseAt(0f).copy(x = 0f, z = 0f, turn = 0f))
    val right = shelf.poseAt(1f)
    assertEquals(1.2f, right.x, tolerance)
    assertEquals(-0.85f, right.z, tolerance)
    assertEquals(-0.62f, right.turn, tolerance)
    val far = shelf.poseAt(-3f)
    assertEquals(-(1.3f * 1.2f + 1.7f * 0.35f), far.x, tolerance)
    assertEquals(-2.4f * 0.85f, far.z, tolerance)
    assertEquals(1.1f, far.turn, tolerance)
    assertFalse(shelf.poseAt(3.4f).shown)
  }

  @Test
  fun focusFadesOverOnePlace() {
    assertEquals(1f, focusAt(0f), tolerance)
    assertEquals(0.5f, focusAt(-0.5f), tolerance)
    assertEquals(0f, focusAt(2f), tolerance)
  }

  @Test
  fun dragMovesOneItemPer110DpAndStaysInRange() {
    assertEquals(2f, dragTarget(from = 1f, dragPx = -110f, perItemPx = 110f, count = 5), tolerance)
    assertEquals(0f, dragTarget(from = 1f, dragPx = 500f, perItemPx = 110f, count = 5), tolerance)
    assertEquals(4f, dragTarget(from = 3f, dragPx = -500f, perItemPx = 110f, count = 5), tolerance)
  }

  @Test
  fun onlyTheFocusedShelfFolderOpens() {
    assertEquals(0f, shelfOpen(focus = 0f, t = 3f, index = 1, reduce = false), tolerance)
    assertEquals(0.6f, shelfOpen(focus = 1f, t = 3f, index = 1, reduce = true), tolerance)
  }

  @Test
  fun folderHeroClosesAsThePageScrolls() {
    assertEquals(0.85f, heroFolderOpen(0.85f, scroll = 0f), tolerance)
    assertEquals(0.085f, heroFolderOpen(0.85f, scroll = 1f), tolerance)
  }
}
