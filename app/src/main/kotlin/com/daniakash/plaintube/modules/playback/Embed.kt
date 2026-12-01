package com.daniakash.plaintube.modules.playback

/** The page that hosts YouTube's player claims this address, so YouTube sees the app ID as the Referer. */
fun playerBaseUrl(applicationId: String): String = "https://$applicationId/"

/** The origin the player page runs in; only it may message the app. */
fun playerOrigin(applicationId: String): String = "https://$applicationId"

private val VideoIdPattern = Regex("^[A-Za-z0-9_-]{11}$")

/** YouTube video IDs are 11 characters from a URL-safe alphabet; nothing else ever reaches the page's script. */
fun isVideoId(id: String): Boolean = VideoIdPattern.matches(id)

/** The script that asks the page to load [videoId], or null when the ID is not a video ID. */
fun loadVideoScript(videoId: String, startSeconds: Int, autoplay: Boolean): String? =
  if (isVideoId(videoId)) "loadVideo('$videoId', ${startSeconds.coerceAtLeast(0)}, $autoplay)" else null

/** The script that sizes the player to the WebView's size on screen, in dp (CSS pixels). */
fun fitScript(widthDp: Int, heightDp: Int): String = "fitTo(${widthDp.coerceAtLeast(0)}, ${heightDp.coerceAtLeast(0)})"

const val PLAY_SCRIPT = "playVideo()"
const val PAUSE_SCRIPT = "pauseVideo()"
