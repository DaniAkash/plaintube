package com.daniakash.plaintube.modules.playback

import androidx.compose.ui.geometry.Rect
import kotlin.math.max

/** YouTube's minimum embedded player size, in dp (one CSS pixel per dp in the WebView). */
const val PLAYER_MIN_DP = 200f

private const val WIDE_W = 16f
private const val WIDE_H = 9f
private const val MOSTLY = 0.5f

/** Player width for the space available: never under the 200 dp floor. */
fun playerWidthDp(availableWidthDp: Float): Float = max(PLAYER_MIN_DP, availableWidthDp)

/** 16:9 at [widthDp], but never shorter than 200 dp; YouTube letterboxes inside its own frame. */
fun playerHeightDp(widthDp: Float): Float = max(PLAYER_MIN_DP, playerWidthDp(widthDp) * WIDE_H / WIDE_W)

/** True when more than half of [player] lies inside [viewport], the part of the screen that can be seen. */
fun isMostlyVisible(player: Rect, viewport: Rect): Boolean {
  val area = player.width * player.height
  if (area <= 0f || !player.overlaps(viewport)) return false
  val seen = player.intersect(viewport)
  return seen.width * seen.height > area * MOSTLY
}

/** What the player must do after a change in where it is or what covers it. */
enum class PlayerCommand {
  Play,
  Pause,
  Nothing,
}

/**
 * When playback may start without a tap (R11) and what a sheet over the player does (R7). [pendingPlay] is a video that
 * wanted to start while it could not; [resumeAfterSheet] remembers a video a sheet interrupted.
 */
data class PlayerGate(
  val mostlyVisible: Boolean = false,
  val resumed: Boolean = true,
  val coveredBySheet: Boolean = false,
  val pendingPlay: Boolean = false,
  val resumeAfterSheet: Boolean = false,
) {
  /** Playback may only start on its own while more than half the player is on screen and nothing covers it. */
  val mayStartOnItsOwn: Boolean
    get() = mostlyVisible && resumed && !coveredBySheet
}

/** A video wants to start on its own: start now if allowed, else wait until it is. Returns whether to start now. */
fun PlayerGate.requestAutoplay(): Pair<PlayerGate, Boolean> =
  if (mayStartOnItsOwn) copy(pendingPlay = false) to true else copy(pendingPlay = true) to false

/** The player moved on or off screen; a waiting video starts once it is mostly visible. */
fun PlayerGate.withVisibility(visible: Boolean): Pair<PlayerGate, PlayerCommand> {
  val next = copy(mostlyVisible = visible)
  return if (next.pendingPlay && next.mayStartOnItsOwn) next.copy(pendingPlay = false) to PlayerCommand.Play
  else next to PlayerCommand.Nothing
}

/** A sheet covers the player: hide and pause it, remembering whether it was playing. */
fun PlayerGate.coveredBySheet(playing: Boolean): Pair<PlayerGate, PlayerCommand> =
  if (coveredBySheet) this to PlayerCommand.Nothing
  else copy(coveredBySheet = true, resumeAfterSheet = playing) to PlayerCommand.Pause

/** The sheet closed: show the player and resume only if the sheet interrupted it. */
fun PlayerGate.uncovered(): Pair<PlayerGate, PlayerCommand> {
  if (!coveredBySheet) return this to PlayerCommand.Nothing
  val next = copy(coveredBySheet = false, resumeAfterSheet = false)
  return next to if (resumeAfterSheet && next.resumed) PlayerCommand.Play else PlayerCommand.Nothing
}

/** The video stays paused when the sheet over it closes, and nothing that waited starts. */
fun PlayerGate.staysPaused(): PlayerGate = copy(pendingPlay = false, resumeAfterSheet = false)

/** The app stopped (home, app switch, screen off): pause, and forget anything waiting to start. */
fun PlayerGate.stopped(): Pair<PlayerGate, PlayerCommand> =
  copy(resumed = false, pendingPlay = false, resumeAfterSheet = false) to PlayerCommand.Pause

/** The app is back; nothing starts until the user taps play. */
fun PlayerGate.started(): PlayerGate = copy(resumed = true)
