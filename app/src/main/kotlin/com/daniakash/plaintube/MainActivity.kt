package com.daniakash.plaintube

import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.AppShell
import com.daniakash.plaintube.app.LocalAppGraph
import com.daniakash.plaintube.app.RouteContent
import com.daniakash.plaintube.app.processGraph
import com.daniakash.plaintube.app.startRoute
import com.daniakash.plaintube.components.player.LocalEmbedPlayer
import com.daniakash.plaintube.components.player.rememberEmbedPlayer
import com.daniakash.plaintube.modules.settings.ThemeMode
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val ready = holdSplashUntil()
    val graph = processGraph(applicationContext)
    val store = graph.settings
    setContent {
      val settings by store.appSettings().collectAsStateWithLifecycle(initialValue = null)
      val scope = rememberCoroutineScope()
      val loaded = settings ?: return@setContent
      SideEffect { ready.set(true) }
      val dark =
        when (loaded.themeMode) {
          ThemeMode.System -> isSystemInDarkTheme()
          ThemeMode.Light -> false
          ThemeMode.Dark -> true
        }
      val player = rememberEmbedPlayer()
      LaunchedEffect(Unit) {
        withFrameNanos {}
        graph.screenDrawn.value = true
      }
      PlainTubeTheme(darkTheme = dark, useWallpaperColors = loaded.useWallpaperColors) {
        CompositionLocalProvider(LocalEmbedPlayer provides player, LocalAppGraph provides graph) {
          AppShell(
            start = startRoute(loaded),
            dark = dark,
            onToggleTheme = {
              scope.launch {
                store.updateSettings { it.copy(themeMode = if (dark) ThemeMode.Light else ThemeMode.Dark) }
              }
            },
          ) { route ->
            RouteContent(route)
          }
        }
      }
    }
  }
}

/**
 * Keeps the launch splash on screen until the returned flag is set, so a cold start shows the splash rather than an
 * empty window while the settings load.
 */
internal fun ComponentActivity.holdSplashUntil(): AtomicBoolean {
  val ready = AtomicBoolean(false)
  val content = findViewById<View>(android.R.id.content)
  content.viewTreeObserver.addOnPreDrawListener(
    object : ViewTreeObserver.OnPreDrawListener {
      override fun onPreDraw(): Boolean {
        if (!ready.get()) return false
        content.viewTreeObserver.removeOnPreDrawListener(this)
        return true
      }
    },
  )
  return ready
}
