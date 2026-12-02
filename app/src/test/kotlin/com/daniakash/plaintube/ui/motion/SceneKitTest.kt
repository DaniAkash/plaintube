package com.daniakash.plaintube.ui.motion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneKitTest {
  private val tolerance = 0.01f

  @Test
  fun worldUnitsMatchThePrototypeCameras() {
    assertEquals(97.2f, dpPerUnit(262.dp, cameraZ = 4.7f).value, 0.1f)
    assertEquals(121.8f, dpPerUnit(262.dp, cameraZ = 3.75f).value, 0.1f)
  }

  @Test
  fun depthShrinksWhatIsFurtherAway() {
    assertEquals(1f, depthScale(6.7f, 0f), tolerance)
    assertEquals(0.859f, depthScale(6.7f, -1.1f), tolerance)
    assertTrue(depthScale(6.7f, 0.55f) > 1f)
  }

  @Test
  fun projectionCentresWhatTheCameraLooksAt() {
    val camera = SceneCamera(y = 0.7f, z = 6.7f, lookY = 0.34f)
    assertEquals(Projected(0f, 0f, 1f), camera.project(0f, 0.34f, 0f, unitPx = 100f))
    val above = camera.project(1f, 1.34f, 0f, unitPx = 100f)
    assertEquals(100f, above.x, tolerance)
    assertEquals(-100f, above.y, tolerance)
  }

  @Test
  fun radiansBecomeDegrees() {
    assertEquals(180f, degrees(PI.toFloat()), tolerance)
    assertEquals(-63.03f, degrees(-1.1f), tolerance)
  }

  @Test
  fun sceneClocksStopWhenMotionIsOffOrTheSceneIsNotSeen() {
    assertTrue(sceneClockRuns(resumed = true, onScreen = true, covered = false, reduce = false))
    assertFalse(sceneClockRuns(resumed = true, onScreen = true, covered = false, reduce = true))
    assertFalse(sceneClockRuns(resumed = true, onScreen = true, covered = true, reduce = false))
    assertFalse(sceneClockRuns(resumed = true, onScreen = false, covered = false, reduce = false))
    assertFalse(sceneClockRuns(resumed = false, onScreen = true, covered = false, reduce = false))
  }

  @Test
  fun phoneTiltStaysInThePointerRange() {
    assertEquals(Offset(0.5f, -0.5f), tiltFrom(Offset(2f, -2f)))
    assertEquals(0.1f, tiltFrom(Offset(0.07f, 0f)).x, tolerance)
  }

  @Test
  fun neutralOrientationStartsAtTheFirstReadingThenDriftsSlowly() {
    val upright = floatArrayOf(0.51f, -0.49f, -0.49f, 0.51f)
    assertArrayEquals(upright, recentre(null, upright), 0f)
    val flat = floatArrayOf(0f, 0f, 0f, 1f)
    val drifted = recentre(flat, quaternionOf(upright))
    assertTrue(drifted[0] > 0f && drifted[0] < 0.02f)
    assertEquals(1f, drifted.sumOf { (it * it).toDouble() }.toFloat(), 0.0001f)
  }

  @Test
  fun oldSensorsWithoutTheScalarPartStillGiveAUnitQuaternion() {
    assertEquals(1f, quaternionOf(floatArrayOf(0f, 0f, 0f))[3], tolerance)
  }

  @Test
  fun pressedCardsLeanTowardTheFinger() {
    val size = IntSize(200, 100)
    assertEquals(Offset(4.5f, -5.5f), pressTiltAngles(Offset.Zero, size))
    assertEquals(Offset.Zero, pressTiltAngles(Offset(100f, 50f), size))
    assertEquals(Offset.Zero, pressTiltAngles(Offset(5f, 5f), IntSize.Zero))
  }
}
