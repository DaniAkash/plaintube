package com.daniakash.plaintube.modules.channels

import java.net.URI

/** What a pasted channel link turned out to be. */
sealed interface ChannelLink {
  /** A channel ID, from a youtube.com/channel/UC... link or on its own. */
  data class Id(val id: String) : ChannelLink

  /**
   * An @handle, /c/ or /user/ link: finding its ID would mean reading a youtube.com page, which PlainTube never does.
   */
  data object Handle : ChannelLink

  /** A link to one video rather than a channel. */
  data object Video : ChannelLink

  /** Anything else. */
  data object NotAChannel : ChannelLink
}

private val ChannelId = Regex("^UC[A-Za-z0-9_-]{22}$")
private val YouTubeHosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com")
private val VideoPaths = listOf("/watch", "/shorts/", "/live/", "/embed/", "/v/")
private val HandlePaths = listOf("/@", "/c/", "/user/")

/** Whether [text] is a YouTube channel ID: UC and 22 URL-safe characters. */
fun isChannelId(text: String): Boolean = ChannelId.matches(text)

/** Reads a pasted link or ID. Only links that carry the channel ID can be added. */
fun parseChannelLink(text: String): ChannelLink {
  val trimmed = text.trim()
  return when {
    isChannelId(trimmed) -> ChannelLink.Id(trimmed)
    trimmed.startsWith("@") -> ChannelLink.Handle
    else -> parseUrl(trimmed)
  }
}

private fun parseUrl(text: String): ChannelLink {
  val uri = runCatching { URI(if ("://" in text) text else "https://$text") }.getOrNull()
  val host = uri?.host?.lowercase()
  val path = uri?.rawPath.orEmpty()
  return when {
    host == "youtu.be" -> ChannelLink.Video
    host == null || host !in YouTubeHosts -> ChannelLink.NotAChannel
    path.startsWith("/channel/") ->
      path.removePrefix("/channel/").substringBefore('/').let {
        if (isChannelId(it)) ChannelLink.Id(it) else ChannelLink.NotAChannel
      }
    VideoPaths.any { path.startsWith(it) } -> ChannelLink.Video
    HandlePaths.any { path.startsWith(it) } -> ChannelLink.Handle
    else -> ChannelLink.NotAChannel
  }
}
