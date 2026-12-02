package com.daniakash.plaintube.modules.playback

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerRulesTest {
  @Test
  fun playerNeverDropsUnder200By200() {
    assertEquals(231.1875f, playerHeightDp(411f), 0.001f)
    assertEquals(202.5f, playerHeightDp(360f), 0.001f)
    assertEquals(200f, playerHeightDp(320f), 0.001f)
    assertEquals(200f, playerHeightDp(150f), 0.001f)
    assertEquals(200f, playerWidthDp(150f), 0.001f)
    assertEquals(514.125f, playerHeightDp(914f), 0.001f)
  }

  @Test
  fun mostlyVisibleMeansMoreThanHalfOnScreen() {
    val screen = Rect(0f, 0f, 411f, 900f)
    val player = Rect(Offset(0f, 100f), Size(411f, 231f))
    assertTrue(isMostlyVisible(player, screen))
    assertTrue(isMostlyVisible(player.translate(0f, -200f), screen))
    assertFalse(isMostlyVisible(player.translate(0f, -116f - 100f), screen))
    assertFalse(isMostlyVisible(player.translate(0f, 2000f), screen))
    assertFalse(isMostlyVisible(Rect.Zero, screen))
  }

  @Test
  fun queuedVideoWaitsWhileThePlayerIsOffScreen() {
    val hidden = PlayerGate(mostlyVisible = false)
    val (waiting, startNow) = hidden.requestAutoplay()
    assertFalse(startNow)
    assertTrue(waiting.pendingPlay)

    assertEquals(PlayerCommand.Play, waiting.withVisibility(true).second)
    assertFalse(waiting.withVisibility(true).first.pendingPlay)

    val (visible, now) = PlayerGate(mostlyVisible = true).requestAutoplay()
    assertTrue(now)
    assertFalse(visible.pendingPlay)
  }

  @Test
  fun aSheetPausesThePlayerAndResumesItOnlyIfItWasPlaying() {
    val playing = PlayerGate(mostlyVisible = true)
    val (covered, pause) = playing.coveredBySheet(playing = true)
    assertEquals(PlayerCommand.Pause, pause)
    assertFalse(covered.mayStartOnItsOwn)
    assertEquals(PlayerCommand.Play, covered.uncovered().second)

    val (coveredPaused, _) = playing.coveredBySheet(playing = false)
    assertEquals(PlayerCommand.Nothing, coveredPaused.uncovered().second)
  }

  @Test
  fun leavingTheAppPausesAndNothingStartsOnReturn() {
    val (stopped, command) = PlayerGate(mostlyVisible = true, pendingPlay = true).stopped()
    assertEquals(PlayerCommand.Pause, command)
    assertFalse(stopped.pendingPlay)
    val back = stopped.started()
    assertEquals(PlayerCommand.Nothing, back.withVisibility(true).second)

    val (coveredThenStopped, _) = PlayerGate(mostlyVisible = true).coveredBySheet(playing = true).first.stopped()
    assertEquals(PlayerCommand.Nothing, coveredThenStopped.started().uncovered().second)
  }

  @Test
  fun bufferingCountsAsPlayingForASheet() {
    assertTrue(PlaybackState.Buffering.isPlayingOrBuffering)
    assertTrue(PlaybackState.Playing.isPlayingOrBuffering)
    assertFalse(PlaybackState.Paused.isPlayingOrBuffering)
    assertFalse(PlaybackState.Cued.isPlayingOrBuffering)
  }

  @Test
  fun aVideoHandedToTheYouTubeAppStaysPausedWhenTheSheetCloses() {
    val covered = PlayerGate(mostlyVisible = true).coveredBySheet(playing = true).first
    assertEquals(PlayerCommand.Nothing, covered.staysPaused().uncovered().second)
    val waiting = PlayerGate(mostlyVisible = false).requestAutoplay().first.staysPaused()
    assertEquals(PlayerCommand.Nothing, waiting.withVisibility(true).second)
  }
}
