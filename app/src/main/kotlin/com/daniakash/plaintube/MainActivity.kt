package com.daniakash.plaintube

import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.AppShell
import com.daniakash.plaintube.app.FeedSchedule
import com.daniakash.plaintube.app.LocalAppGraph
import com.daniakash.plaintube.app.RouteContent
import com.daniakash.plaintube.app.startRoute
import com.daniakash.plaintube.components.player.LocalEmbedPlayer
import com.daniakash.plaintube.components.player.rememberEmbedPlayer
import com.daniakash.plaintube.modules.data.deviceStores
import com.daniakash.plaintube.modules.db.libraryDatabase
import com.daniakash.plaintube.modules.feeds.feedHttpClient
import com.daniakash.plaintube.modules.feeds.feedRefresher
import com.daniakash.plaintube.modules.feeds.youTubeFeedSource
import com.daniakash.plaintube.modules.settings.ThemeMode
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.settingsStore
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val ready = holdSplashUntil()
    val store = applicationContext.settingsStore
    val library = libraryDatabase(applicationContext)
    // OkHttp's set-up is slow on a busy phone, so the first feed fetch builds the client off the main thread.
    val http = lazy { feedHttpClient(applicationContext) }
    val source = youTubeFeedSource(http)
    val graph =
      AppGraph(
        library = library,
        settings = store,
        feeds = feedRefresher(lifecycleScope, library, store, source),
        stores = deviceStores(applicationContext, http),
      )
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
      FeedSchedule(graph, onboarded = loaded.onboarded)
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
