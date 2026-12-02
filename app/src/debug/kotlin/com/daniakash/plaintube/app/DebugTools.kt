package com.daniakash.plaintube.app

import android.content.Context
import android.util.Log
import android.webkit.WebView
import androidx.compose.runtime.Composable
import com.daniakash.plaintube.modules.feeds.ChannelFetch
import com.daniakash.plaintube.modules.feeds.ChannelVideoSource
import com.daniakash.plaintube.screens.playerlab.PlayerLabScreen
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.delay

/** Debug builds add a way into the player lab. */
val DebugLinks: List<Pair<String, Route>> = listOf("Player lab" to PlayerLab)

fun isDebugRoute(route: Route): Boolean = route == PlayerLab

/** Draws a debug-only screen. */
@Composable
fun DebugRoute(route: Route) {
  if (route == PlayerLab) PlayerLabScreen()
}

/** Debug builds let Chrome DevTools inspect the player page. It starts WebView, so it runs when the player is made. */
fun enableDebugTools() = WebView.setWebContentsDebuggingEnabled(true)

/** Debug builds log the player's size on every layout, to check the 200 dp floor through each animation frame. */
fun tracePlayerFrame(widthDp: Float, heightDp: Float) {
  if (Log.isLoggable(PLAYER_TAG, Log.DEBUG)) Log.d(PLAYER_TAG, "frame %.1f x %.1f dp".format(widthDp, heightDp))
}

private const val PLAYER_TAG = "PlainTubePlayer"

/**
 * Debug builds answer feed requests from a stand-in instead of YouTube while `files/debug-feeds` exists in the app's
 * data. It answers every channel with no uploads after a network-like wait, so refresh behaviour can be checked on a
 * device without asking YouTube for anything.
 */
fun debugFeedSource(real: ChannelVideoSource, context: Context): ChannelVideoSource {
  val flag = File(context.filesDir, DEBUG_FEEDS_FILE)
  return ChannelVideoSource { id ->
    if (!flag.exists()) return@ChannelVideoSource real.latest(id)
    delay(Random.nextLong(STAND_IN_MIN_MS, STAND_IN_MAX_MS))
    traceFeeds("stand-in answered $id")
    ChannelFetch.Videos(emptyList())
  }
}

/** Debug builds log feed refresh steps when the PlainTubeFeeds tag is enabled. */
fun traceFeeds(message: String) {
  if (Log.isLoggable(FEEDS_TAG, Log.DEBUG)) Log.d(FEEDS_TAG, message)
}

private const val DEBUG_FEEDS_FILE = "debug-feeds"
private const val STAND_IN_MIN_MS = 300L
private const val STAND_IN_MAX_MS = 900L
private const val FEEDS_TAG = "PlainTubeFeeds"
