package com.daniakash.plaintube.modules.handoff

import java.net.URI

const val YOUTUBE_PACKAGE = "com.google.android.youtube"

/** Where a navigation out of the player page goes. */
enum class LinkTarget {
  StayInPlayer,
  YouTubeApp,
  Browser,
  Block,
}

private val YouTubeHosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be")

/** YouTube links leave for the YouTube app (or the browser without it); the player page never navigates away. */
fun linkTarget(url: String, applicationId: String): LinkTarget {
  val uri = runCatching { URI(url) }.getOrNull()
  val scheme = uri?.scheme?.lowercase()
  val host = uri?.host?.lowercase()
  return when {
    url == "about:blank" -> LinkTarget.StayInPlayer
    scheme != "https" && scheme != "http" -> LinkTarget.Block
    host == applicationId -> LinkTarget.StayInPlayer
    host in YouTubeHosts -> LinkTarget.YouTubeApp
    host != null -> LinkTarget.Browser
    else -> LinkTarget.Block
  }
}

/** The public watch page for a video. */
fun watchUrl(videoId: String): String = "https://www.youtube.com/watch?v=$videoId"
