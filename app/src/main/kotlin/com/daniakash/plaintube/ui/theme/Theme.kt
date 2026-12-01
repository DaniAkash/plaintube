package com.daniakash.plaintube.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Blueberry = Color(0xFF4F5BD5)
private val BlueberryDark = Color(0xFF8E97FF)

private val FallbackLight = lightColorScheme(primary = Blueberry)
private val FallbackDark = darkColorScheme(primary = BlueberryDark)

/** Material You colours from the wallpaper on Android 12 and later, blueberry everywhere else. */
@Composable
fun PlainTubeTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = colorScheme(darkTheme), content = content)
}

@Composable
private fun colorScheme(darkTheme: Boolean): ColorScheme =
  when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> FallbackDark
    else -> FallbackLight
  }
