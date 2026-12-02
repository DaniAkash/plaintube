package com.daniakash.plaintube.modules.pip

import androidx.compose.ui.unit.IntRect
import com.daniakash.plaintube.modules.playback.PLAYER_MIN_DP

/** The picture-in-picture window shapes PlainTube asks for, widest first. */
enum class PipAspect(val width: Int, val height: Int) {
  Wide(width = 16, height = 9),
  ThreeByTwo(width = 3, height = 2),
  FourByThree(width = 4, height = 3),
  Square(width = 1, height = 1);

  val ratio: Float
    get() = width.toFloat() / height
}

/** Android keeps a picture-in-picture window this far from each screen edge. */
private const val EDGE_INSET_DP = 16f

/** The tallest shape Android sizes a phone's picture-in-picture window for, 9:16. */
private const val TALLEST = 9f / 16f

/**
 * The tallest a picture-in-picture window of [aspect] can be pinched to on a phone whose shortest edge is
 * [shortestEdgeDp], following Android's phone size rules (AOSP PhoneSizeSpecSource).
 */
fun maxPipHeightDp(shortestEdgeDp: Float, aspect: Float): Float {
  val usable = shortestEdgeDp - 2 * EDGE_INSET_DP
  val maxWidth = TALLEST * usable + usable * (aspect - TALLEST) / (1 + aspect)
  return maxWidth / aspect
}

/**
 * The widest shape whose window can stay at least 200 dp tall, so YouTube's player is never smaller than it allows;
 * null when no shape fits and picture-in-picture is not offered.
 */
fun pipAspectFor(shortestEdgeDp: Float): PipAspect? =
  PipAspect.entries.firstOrNull { maxPipHeightDp(shortestEdgeDp, it.ratio) >= PLAYER_MIN_DP }

/**
 * What Android should do with the app when the user leaves it, and which buttons the small window shows; [canPlay] is
 * false while the window is under YouTube's 200 dp floor.
 */
data class PipPlan(
  val autoEnter: Boolean,
  val aspect: PipAspect?,
  val playing: Boolean,
  val hasNext: Boolean,
  val canPlay: Boolean = true,
)

/**
 * Leaving the app moves the video into a small window only while the setting is on, a video is playing and a window
 * shape fits the screen. Otherwise leaving the app pauses it, as always. [windowFits] says whether the app's window is
 * at least 200 dp on its shortest edge right now.
 */
fun pipPlan(
  settingOn: Boolean,
  shortestEdgeDp: Float,
  playing: Boolean,
  hasNext: Boolean,
  windowFits: Boolean = true,
): PipPlan {
  val aspect = pipAspectFor(shortestEdgeDp)
  return PipPlan(
    autoEnter = settingOn && playing && aspect != null,
    aspect = aspect,
    playing = playing,
    hasNext = hasNext,
    canPlay = windowFits,
  )
}

/** True when a window [widthDp] by [heightDp] is big enough for YouTube's player. */
fun windowFitsPlayer(widthDp: Int, heightDp: Int): Boolean = minOf(widthDp, heightDp) >= PLAYER_MIN_DP

/** The part of [player] the window grows out of: the largest rectangle of [aspect] centred in it. */
fun pipSourceHint(player: IntRect, aspect: PipAspect): IntRect {
  val width = player.width
  val height = player.height
  if (width <= 0 || height <= 0) return player
  return if (width * aspect.height > height * aspect.width) {
    val cropped = height * aspect.width / aspect.height
    val left = player.left + (width - cropped) / 2
    IntRect(left, player.top, left + cropped, player.bottom)
  } else {
    val cropped = width * aspect.height / aspect.width
    val top = player.top + (height - cropped) / 2
    IntRect(player.left, top, player.right, top + cropped)
  }
}
