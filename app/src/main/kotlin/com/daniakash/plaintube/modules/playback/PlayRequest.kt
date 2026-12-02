package com.daniakash.plaintube.modules.playback

import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.random.Random

/** A tap on one video, or a whole list asked for with Play all or Shuffle. */
enum class PlayKind {
  Video,
  All,
  Shuffled,
}

/**
 * Asks the player to play [videoIds] from [startIndex]; [label] names the queue, such as a folder, and [folderId] is
 * the folder a video was picked from. For a tap in a playlist, [videoIds] is the whole playlist; see [answerTo].
 */
data class PlayRequest(
  val videoIds: List<String>,
  val startIndex: Int = 0,
  val label: String = "",
  val folderId: Long? = null,
  val kind: PlayKind = PlayKind.Video,
)

/** Where screens send play requests; the shell's player answers them. */
val LocalPlayQueue = staticCompositionLocalOf<(PlayRequest) -> Unit> { {} }

/** A Fisher-Yates shuffle with a source of randomness the caller can fix. */
fun shuffled(ids: List<String>, random: Random = Random.Default): List<String> = ids.shuffled(random)
