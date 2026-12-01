package com.daniakash.plaintube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.AppShell
import com.daniakash.plaintube.app.Home
import com.daniakash.plaintube.app.LocalNavigator
import com.daniakash.plaintube.app.PlaceholderRoute
import com.daniakash.plaintube.app.Welcome
import com.daniakash.plaintube.app.enableDebugTools
import com.daniakash.plaintube.components.player.LocalEmbedPlayer
import com.daniakash.plaintube.components.player.rememberEmbedPlayer
import com.daniakash.plaintube.modules.settings.ThemeMode
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.settingsStore
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    enableDebugTools()
    val store = applicationContext.settingsStore
    setContent {
      val settings by store.appSettings().collectAsStateWithLifecycle(initialValue = null)
      val scope = rememberCoroutineScope()
      val loaded = settings ?: return@setContent
      val dark =
        when (loaded.themeMode) {
          ThemeMode.System -> isSystemInDarkTheme()
          ThemeMode.Light -> false
          ThemeMode.Dark -> true
        }
      val player = rememberEmbedPlayer()
      PlainTubeTheme(darkTheme = dark, useWallpaperColors = loaded.useWallpaperColors) {
        CompositionLocalProvider(LocalEmbedPlayer provides player) {
          AppShell(
            start = if (loaded.onboarded) Home else Welcome,
            dark = dark,
            onToggleTheme = {
              scope.launch {
                store.updateSettings { it.copy(themeMode = if (dark) ThemeMode.Light else ThemeMode.Dark) }
              }
            },
          ) { route ->
            val nav = LocalNavigator.current
            PlaceholderRoute(route, nav) {
              scope.launch { store.updateSettings { it.copy(onboarded = true) } }
              nav.setRoot(Home)
            }
          }
        }
      }
    }
  }
}
