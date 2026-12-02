package com.daniakash.plaintube.app

import android.util.Log
import android.webkit.WebView
import androidx.compose.runtime.Composable
import com.daniakash.plaintube.screens.playerlab.PlayerLabScreen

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
