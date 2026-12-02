package com.daniakash.plaintube.modules.pip

import androidx.compose.ui.unit.IntRect

/** The picture-in-picture window takes the video's own 16:9 shape. */
const val PIP_ASPECT_WIDTH = 16
const val PIP_ASPECT_HEIGHT = 9

/** What Android should do with the app when the user leaves it, and which buttons the small window shows. */
data class PipPlan(val autoEnter: Boolean, val playing: Boolean, val hasNext: Boolean)

/**
 * Leaving the app moves the video into a small window only while the setting is on and a video is playing. Otherwise
 * leaving the app pauses it, as always.
 */
fun pipPlan(settingOn: Boolean, playing: Boolean, hasNext: Boolean): PipPlan =
  PipPlan(autoEnter = settingOn && playing, playing = playing, hasNext = hasNext)

/** The part of [player] the window grows out of: the largest 16:9 rectangle centred in it. */
fun pipSourceHint(player: IntRect): IntRect {
  val width = player.width
  val height = player.height
  if (width <= 0 || height <= 0) return player
  return if (width * PIP_ASPECT_HEIGHT > height * PIP_ASPECT_WIDTH) {
    val cropped = height * PIP_ASPECT_WIDTH / PIP_ASPECT_HEIGHT
    val left = player.left + (width - cropped) / 2
    IntRect(left, player.top, left + cropped, player.bottom)
  } else {
    val cropped = width * PIP_ASPECT_HEIGHT / PIP_ASPECT_WIDTH
    val top = player.top + (height - cropped) / 2
    IntRect(player.left, top, player.right, top + cropped)
  }
}
