package com.daniakash.plaintube.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.blend.Blend
import com.materialkolor.palettes.TonalPalette

private val SunflowerBase = Color(0xFFFFD45C)
private val SkyBase = Color(0xFF7CC4FA)
private val SageBase = Color(0xFF9AD7A8)
private val TangerineBase = Color(0xFFFFA94D)
private val PeriwinkleBase = Color(0xFFA5ADFF)
private val CoralBase = Color(0xFFFF8B7B)
private val BlushBase = Color(0xFFF9A8D4)

/** The colours a user can give a folder; creator coins reuse the same seven. */
enum class FolderColor(val label: String, val base: Color) {
  Sunflower("Sunflower", SunflowerBase),
  Sky("Sky", SkyBase),
  Sage("Sage", SageBase),
  Tangerine("Tangerine", TangerineBase),
  Periwinkle("Periwinkle", PeriwinkleBase),
  Coral("Coral", CoralBase),
  Blush("Blush", BlushBase),
}

/** The app's colour roles, named after the prototype's design tokens. */
@Immutable
data class PlainTubeColors(
  val bg: Color,
  val bg2: Color,
  val surface: Color,
  val surface2: Color,
  val surface3: Color,
  val text: Color,
  val muted: Color,
  val faint: Color,
  val line: Color,
  val line2: Color,
  val shadowNear: Color,
  val shadowFar: Color,
  val primary: Color,
  val primary2: Color,
  val primaryInk: Color,
  val primarySoft: Color,
  val onSoft: Color,
  val errBg: Color,
  val errFg: Color,
  val errLine: Color,
  val warn: Color,
  val toastBg: Color,
  val toastFg: Color,
  val toastLink: Color,
  val chipOnBg: Color,
  val chipOnFg: Color,
  val mark1: Color,
  val mark2: Color,
  val markDot: Color,
  val folderInk: Color,
  val folders: Map<FolderColor, Color>,
  val dynamic: Boolean,
)

val FolderInk = Color(0xFF2A211B)

val DefaultLightColors =
  PlainTubeColors(
    bg = Color(0xFFFBF7F2),
    bg2 = Color(0xFFF3ECE3),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF5EFE7),
    surface3 = Color(0xFFE8DFD3),
    text = Color(0xFF221C17),
    muted = Color(0xFF6B5F55),
    faint = Color(0xFF8A7E74),
    line = Color(0x1C4A341E),
    line2 = Color(0x334A341E),
    shadowNear = Color(0x124A341E),
    shadowFar = Color(0x334A341E),
    primary = Color(0xFF4F5BD5),
    primary2 = Color(0xFF6873EA),
    primaryInk = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFECEDFF),
    onSoft = Color(0xFF3B45B8),
    errBg = Color(0xFFFFF0E6),
    errFg = Color(0xFF8A3A12),
    errLine = Color(0xFFF6C9AC),
    warn = Color(0xFF9A5B00),
    toastBg = Color(0xFF221C17),
    toastFg = Color(0xFFFBF7F2),
    toastLink = Color(0xFFB8BEFF),
    chipOnBg = Color(0xFF221C17),
    chipOnFg = Color(0xFFFBF7F2),
    mark1 = Color(0xFF3E4AC4),
    mark2 = Color(0xFF6E79EE),
    markDot = Color(0xFFFFD45C),
    folderInk = FolderInk,
    folders = FolderColor.entries.associateWith { it.base },
    dynamic = false,
  )

val DefaultDarkColors =
  DefaultLightColors.copy(
    bg = Color(0xFF16130F),
    bg2 = Color(0xFF0F0D0A),
    surface = Color(0xFF221E19),
    surface2 = Color(0xFF2A251F),
    surface3 = Color(0xFF3A332B),
    text = Color(0xFFF5EEE5),
    muted = Color(0xFFB4A89B),
    faint = Color(0xFF857A6E),
    line = Color(0x17FFECD6),
    line2 = Color(0x2BFFECD6),
    shadowNear = Color(0x38000000),
    shadowFar = Color(0x8C000000),
    primary = Color(0xFF8E97FF),
    primary2 = Color(0xFFA3AAFF),
    primaryInk = Color(0xFF15132B),
    primarySoft = Color(0x268E97FF),
    onSoft = Color(0xFFBCC1FF),
    errBg = Color(0xFF3A2418),
    errFg = Color(0xFFFFD8BF),
    errLine = Color(0xFF6B3E22),
    warn = Color(0xFFFFD166),
    toastBg = Color(0xFFF5EEE5),
    toastFg = Color(0xFF16130F),
    toastLink = Color(0xFF3B45B8),
    chipOnBg = Color(0xFFF5EEE5),
    chipOnFg = Color(0xFF16130F),
  )

val LocalPlainTubeColors = staticCompositionLocalOf { DefaultLightColors }

/** Nudges a user-picked colour toward the theme's primary hue, keeping chroma and tone. */
fun harmonizeToward(base: Color, primary: Color): Color = Color(Blend.harmonize(base.toArgb(), primary.toArgb()))

private fun Color.withAlpha(alpha: Float) = copy(alpha = alpha)

/** Maps a Material You scheme onto the prototype's roles, the same way the prototype maps its simulated wallpapers. */
fun dynamicPlainTubeColors(scheme: ColorScheme, dark: Boolean): PlainTubeColors {
  val primaryTones = TonalPalette.fromInt(scheme.primary.toArgb())
  val tertiaryTones = TonalPalette.fromInt(scheme.tertiary.toArgb())
  fun tone(palette: TonalPalette, light: Int, darkTone: Int) = Color(palette.tone(if (dark) darkTone else light))
  val lineAlpha = if (dark) 0.24f else 0.2f
  val line2Alpha = if (dark) 0.42f else 0.36f
  val nearAlpha = if (dark) 0.24f else 0.07f
  val farAlpha = if (dark) 0.55f else 0.2f
  val shadowInk = if (dark) Color.Black else scheme.onSurface
  return PlainTubeColors(
    bg = scheme.surface,
    bg2 = scheme.surfaceContainer,
    surface = if (dark) scheme.surfaceContainer else scheme.surfaceContainerLowest,
    surface2 = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
    surface3 = scheme.surfaceContainerHighest,
    text = scheme.onSurface,
    muted = scheme.onSurfaceVariant,
    faint = scheme.outline,
    line = scheme.outline.withAlpha(lineAlpha),
    line2 = scheme.outline.withAlpha(line2Alpha),
    shadowNear = shadowInk.withAlpha(nearAlpha),
    shadowFar = shadowInk.withAlpha(farAlpha),
    primary = scheme.primary,
    primary2 = tone(primaryTones, light = 50, darkTone = 85),
    primaryInk = scheme.onPrimary,
    primarySoft = scheme.secondaryContainer,
    onSoft = scheme.onSecondaryContainer,
    errBg = scheme.errorContainer,
    errFg = scheme.onErrorContainer,
    errLine = scheme.outlineVariant,
    warn = scheme.tertiary,
    toastBg = scheme.inverseSurface,
    toastFg = scheme.inverseOnSurface,
    toastLink = scheme.inversePrimary,
    chipOnBg = scheme.secondaryContainer,
    chipOnFg = scheme.onSecondaryContainer,
    mark1 = tone(primaryTones, light = 35, darkTone = 60),
    mark2 = tone(primaryTones, light = 58, darkTone = 78),
    markDot = tone(tertiaryTones, light = 78, darkTone = 82),
    folderInk = FolderInk,
    folders = FolderColor.entries.associateWith { harmonizeToward(it.base, scheme.primary) },
    dynamic = true,
  )
}
