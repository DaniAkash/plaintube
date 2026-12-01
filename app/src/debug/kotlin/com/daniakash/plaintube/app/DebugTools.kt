package com.daniakash.plaintube.app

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

/** Debug builds let Chrome DevTools inspect the player page. */
fun enableDebugTools() = WebView.setWebContentsDebuggingEnabled(true)
