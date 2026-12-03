package com.daniakash.plaintube.app

import android.content.Context
import android.util.Log
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.room.InvalidationTracker
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.feeds.ChannelFetch
import com.daniakash.plaintube.modules.feeds.ChannelVideoSource
import com.daniakash.plaintube.modules.updates.UpdateFetch
import com.daniakash.plaintube.modules.updates.UpdateSource
import com.daniakash.plaintube.modules.updates.parseManifest
import com.daniakash.plaintube.screens.playerlab.PlayerLabScreen
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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
 * data, so refresh behaviour can be checked on a device without asking YouTube for anything. After a network-like wait
 * it answers every channel with no uploads, or, when the file says `refuse`, with a 429 asking for two hours.
 */
fun debugFeedSource(real: ChannelVideoSource, context: Context): ChannelVideoSource {
  val flag = File(context.filesDir, DEBUG_FEEDS_FILE)
  return ChannelVideoSource { id ->
    if (!flag.exists()) return@ChannelVideoSource real.latest(id)
    delay(Random.nextLong(STAND_IN_MIN_MS, STAND_IN_MAX_MS))
    val refuse = flag.readText().trim() == "refuse"
    traceFeeds("stand-in ${if (refuse) "refused" else "answered"} $id")
    if (refuse) ChannelFetch.Refused(TOO_MANY_REQUESTS, STAND_IN_RETRY_AFTER_MS) else ChannelFetch.Videos(emptyList())
  }
}

/**
 * Debug builds read `files/debug-update.json` in the app's data, while it exists, instead of the latest release on
 * GitHub, so the update notice can be checked on a device without a release.
 */
fun debugUpdateSource(real: UpdateSource, context: Context): UpdateSource {
  val file = File(context.filesDir, DEBUG_UPDATE_FILE)
  return UpdateSource {
    if (!file.exists()) return@UpdateSource real.latest()
    delay(Random.nextLong(STAND_IN_MIN_MS, STAND_IN_MAX_MS))
    withContext(Dispatchers.IO) { parseManifest(file.readText()) }?.let(UpdateFetch::Latest)
      ?: UpdateFetch.Unusable("Not a manifest")
  }
}

/** Debug builds log feed refresh steps when the PlainTubeFeeds tag is enabled. */
fun traceFeeds(message: String) {
  if (Log.isLoggable(FEEDS_TAG, Log.DEBUG)) Log.d(FEEDS_TAG, message)
}

/** Debug builds count every change Room announces to the video table, logged under the PlainTubeFeeds tag. */
fun traceInvalidations(library: PlainTubeDatabase) {
  var count = 0
  library.invalidationTracker.addObserver(
    object : InvalidationTracker.Observer("video") {
      override fun onInvalidated(tables: Set<String>) {
        count++
        traceFeeds("video invalidated, $count so far")
      }
    },
  )
}

private const val DEBUG_FEEDS_FILE = "debug-feeds"
private const val DEBUG_UPDATE_FILE = "debug-update.json"
private const val STAND_IN_MIN_MS = 300L
private const val STAND_IN_MAX_MS = 900L
private const val STAND_IN_RETRY_AFTER_MS = 2L * 60 * 60 * 1000
private const val TOO_MANY_REQUESTS = 429
private const val FEEDS_TAG = "PlainTubeFeeds"
