package com.daniakash.plaintube.modules.playback

/** What YouTube's player reports, read from the page's messages. */
sealed interface PlayerEvent {
  data object ApiLoaded : PlayerEvent

  data object Ready : PlayerEvent

  data class StateChanged(val state: PlaybackState) : PlayerEvent

  data class Failed(val code: Int) : PlayerEvent

  data class Duration(val seconds: Int) : PlayerEvent

  /** How far into the video the player is, sent every few seconds while it plays and when it stops. */
  data class Time(val seconds: Int) : PlayerEvent
}

/** The IFrame API's player states. */
enum class PlaybackState(val code: Int) {
  Unstarted(code = -1),
  Ended(code = 0),
  Playing(code = 1),
  Paused(code = 2),
  Buffering(code = 3),
  Cued(code = 5),
}

/** Playing, or buffering on its way to playing; a sheet that interrupts either resumes it afterwards. */
val PlaybackState.isPlayingOrBuffering: Boolean
  get() = this == PlaybackState.Playing || this == PlaybackState.Buffering

/** Turns one page message ("state:1", "error:150", ...) into an event; unknown messages are ignored. */
fun parsePlayerMessage(message: String): PlayerEvent? {
  val name = message.substringBefore(':')
  val value = message.substringAfter(':', missingDelimiterValue = "")
  return when (name) {
    "api" -> PlayerEvent.ApiLoaded
    "ready" -> PlayerEvent.Ready
    "state" ->
      value
        .toIntOrNull()
        ?.let { code -> PlaybackState.entries.firstOrNull { it.code == code } }
        ?.let(PlayerEvent::StateChanged)
    "error" -> value.toIntOrNull()?.let(PlayerEvent::Failed)
    "duration" -> value.toDoubleOrNull()?.toInt()?.takeIf { it > 0 }?.let(PlayerEvent::Duration)
    "time" -> value.toDoubleOrNull()?.toInt()?.takeIf { it >= 0 }?.let(PlayerEvent::Time)
    else -> null
  }
}

private const val INVALID_PARAMETER = 2
private const val HTML5_ERROR = 5
private const val NOT_FOUND = 100
private const val EMBED_BLOCKED = 101
private const val EMBED_BLOCKED_TOO = 150
private const val CLIENT_REJECTED = 152
private const val NO_CLIENT_IDENTITY = 153

/** Why YouTube's player stopped, in words; every error leads to the same "can't play here" sheet. */
fun playerErrorReason(code: Int): String =
  when (code) {
    INVALID_PARAMETER -> "The link to this video isn't valid."
    HTML5_ERROR -> "YouTube's player couldn't play this video here."
    NOT_FOUND -> "This video was removed or made private."
    EMBED_BLOCKED,
    EMBED_BLOCKED_TOO -> "Its owner doesn't allow it to play in other apps."
    CLIENT_REJECTED,
    NO_CLIENT_IDENTITY -> "YouTube didn't accept PlainTube's player for this video."
    else -> "YouTube's player stopped with error $code."
  }
