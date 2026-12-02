package com.daniakash.plaintube.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import com.daniakash.plaintube.ui.motion.ProvideReduceMotion

/** Material You colours from the wallpaper on Android 12 and later, blueberry everywhere else. */
@Composable
fun PlainTubeTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  useWallpaperColors: Boolean = true,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val dynamicScheme =
    if (useDynamicColor(useWallpaperColors) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
      null
    }
  val (scheme, colors) = plainTubeSchemes(darkTheme, dynamicScheme)
  CompositionLocalProvider(LocalPlainTubeColors provides colors) {
    MaterialTheme(colorScheme = scheme, typography = PlainTubeTypography, shapes = PlainTubeShapes) {
      CompositionLocalProvider(LocalContentColor provides colors.text) { ProvideReduceMotion(content) }
    }
  }
}

/** The app's colour roles for the current theme. */
val plainTubeColors: PlainTubeColors
  @Composable @ReadOnlyComposable get() = LocalPlainTubeColors.current
