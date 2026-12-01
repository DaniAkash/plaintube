package com.daniakash.plaintube.components.scenes

import com.daniakash.plaintube.modules.takeout.TakeoutFile
import com.daniakash.plaintube.modules.takeout.TakeoutKind
import com.daniakash.plaintube.screens.importing.loggedFiles
import com.daniakash.plaintube.screens.importing.secondsSince
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnpackTimelineTest {
  private val tolerance = 0.001f

  @Test
  fun timelineKeepsThePrototypeOffsets() {
    assertEquals(0.95f, fileStart(0), tolerance)
    assertEquals(0.95f + 6 * 0.26f, fileStart(6), tolerance)
    assertEquals(0.95f + 7 * 0.26f + 0.25f, coinStart(7, 0), tolerance)
    assertEquals(0.95f + 7 * 0.26f + 0.25f + 27 * 0.045f + 0.55f, unpackLength(7, 28), tolerance)
    assertEquals(0.95f + 0.26f + 0.25f + 0.55f, unpackLength(1, 0), tolerance)
  }

  @Test
  fun filesComeOutOneByOne() {
    assertEquals(0, filesOutAt(0.9f, 7))
    assertEquals(1, filesOutAt(0.95f, 7))
    assertEquals(3, filesOutAt(1.5f, 7))
    assertEquals(7, filesOutAt(9f, 7))
  }

  @Test
  fun boxHopsThenTheLidSwingsOpen() {
    assertEquals(0f, boxHop(0.1f), tolerance)
    assertEquals(0.05f, boxHop(0.15f + 0.09f), tolerance)
    assertEquals(0f, boxHop(0.6f), tolerance)
    assertEquals(0f, lidTurn(0.5f), tolerance)
    assertEquals(-2.62f, lidTurn(1.1f), tolerance)
  }

  @Test
  fun filesStackAboveTheBoxAndCoinsLandInRowsOfSix() {
    val top = fileAt(9f, index = 0, count = 3)
    assertEquals(1.02f + 2 * 0.35f, top.at.y, tolerance)
    assertEquals(-0.2f, top.at.z, tolerance)
    assertEquals(1f, top.scale, tolerance)
    assertFalse(fileAt(0.5f, index = 0, count = 3).out)

    val first = coinAt(30f, index = 0, files = 3)
    assertEquals(-2.5f * 0.38f, first.at.x, tolerance)
    assertEquals(1f, first.at.z, tolerance)
    assertEquals(0.03f, first.at.y, tolerance)
    val secondRow = coinAt(30f, index = 6, files = 3)
    assertEquals(-2.5f * 0.38f + 0.1f, secondRow.at.x, tolerance)
    assertEquals(1.36f, secondRow.at.z, tolerance)
    assertTrue(coinAt(30f, index = 6, files = 3).out)
  }

  @Test
  fun theLogNamesFilesAsTheyRiseAndEveryFileAtTheEnd() {
    val files = (1..9).map { TakeoutFile("f$it.csv", TakeoutKind.Other, rows = 0, format = null, head = "") }
    assertEquals(0, loggedFiles(files, 0.5f, length = 5f).size)
    assertEquals(2, loggedFiles(files, 1.3f, length = 5f).size)
    assertEquals(9, loggedFiles(files, 5f, length = 5f).size)
  }

  @Test
  fun aRebuiltPageResumesFromTheTimeAlreadyPlayed() {
    assertEquals(1.5f, secondsSince(startedAt = 10_000L, now = 11_500L), tolerance)
    assertEquals(0f, secondsSince(startedAt = 10_000L, now = 9_000L), tolerance)
  }
}
