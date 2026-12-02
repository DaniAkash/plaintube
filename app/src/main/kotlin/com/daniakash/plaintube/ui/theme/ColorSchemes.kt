package com.daniakash.plaintube.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/** The blueberry palette, used when wallpaper colours are off or below Android 12. */
val PlainTubeLightScheme: ColorScheme = staticScheme(DefaultLightColors, dark = false)

val PlainTubeDarkScheme: ColorScheme = staticScheme(DefaultDarkColors, dark = true)

private fun staticScheme(c: PlainTubeColors, dark: Boolean): ColorScheme {
  val soft = c.primarySoft.compositeOver(c.bg)
  val container = if (dark) Color(0xFF30345F) else Color(0xFFDFE2FF)
  val base = if (dark) darkColorScheme() else lightColorScheme()
  return base.copy(
    primary = c.primary,
    onPrimary = c.primaryInk,
    primaryContainer = container,
    onPrimaryContainer = c.onSoft,
    inversePrimary = c.toastLink,
    secondary = c.onSoft,
    onSecondary = c.primaryInk,
    secondaryContainer = soft,
    onSecondaryContainer = c.onSoft,
    tertiary = c.warn,
    tertiaryContainer = c.errBg,
    onTertiaryContainer = c.errFg,
    background = c.bg,
    onBackground = c.text,
    surface = c.bg,
    onSurface = c.text,
    surfaceVariant = c.surface3,
    onSurfaceVariant = c.muted,
    surfaceTint = c.primary,
    inverseSurface = c.toastBg,
    inverseOnSurface = c.toastFg,
    error = c.errFg,
    errorContainer = c.errBg,
    onErrorContainer = c.errFg,
    outline = c.faint,
    outlineVariant = c.surface3,
    surfaceBright = c.bg,
    surfaceDim = c.bg2,
    surfaceContainerLowest = if (dark) c.bg2 else c.surface,
    surfaceContainerLow = if (dark) c.surface else c.surface2,
    surfaceContainer = if (dark) c.surface else c.bg2,
    surfaceContainerHigh = if (dark) c.surface2 else c.bg2,
    surfaceContainerHighest = c.surface3,
  )
}

/** Wallpaper colours need Android 12 and the user's say-so; everything else gets the blueberry palette. */
fun useDynamicColor(useWallpaperColors: Boolean, sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
  useWallpaperColors && sdkInt >= Build.VERSION_CODES.S

/** Picks the Material scheme and the matching app colour roles. */
fun plainTubeSchemes(dark: Boolean, dynamicScheme: ColorScheme?): Pair<ColorScheme, PlainTubeColors> =
  when {
    dynamicScheme != null -> dynamicScheme to dynamicPlainTubeColors(dynamicScheme, dark)
    dark -> PlainTubeDarkScheme to DefaultDarkColors
    else -> PlainTubeLightScheme to DefaultLightColors
  }
