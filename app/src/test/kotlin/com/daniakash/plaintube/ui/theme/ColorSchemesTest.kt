package com.daniakash.plaintube.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct
import kotlin.math.abs
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorSchemesTest {
  @Test
  fun wallpaperColoursNeedAndroid12AndTheSetting() {
    assertTrue(useDynamicColor(useWallpaperColors = true, sdkInt = 31))
    assertFalse(useDynamicColor(useWallpaperColors = false, sdkInt = 36))
    assertFalse(useDynamicColor(useWallpaperColors = true, sdkInt = 30))
  }

  @Test
  fun fallbackIsTheBlueberryPalette() {
    val (light, lightColors) = plainTubeSchemes(dark = false, dynamicScheme = null)
    assertEquals(Color(0xFF4F5BD5), light.primary)
    assertEquals(Color(0xFFFBF7F2), light.surface)
    assertEquals(Color(0xFF3E4AC4), lightColors.mark1)
    assertFalse(lightColors.dynamic)

    val (dark, darkColors) = plainTubeSchemes(dark = true, dynamicScheme = null)
    assertEquals(Color(0xFF8E97FF), dark.primary)
    assertEquals(Color(0xFF16130F), darkColors.bg)
    assertEquals(Color(0xFF15132B), darkColors.primaryInk)
  }

  @Test
  fun fallbackKeepsFolderColoursAsPicked() {
    val (_, colors) = plainTubeSchemes(dark = false, dynamicScheme = null)
    FolderColor.entries.forEach { assertEquals(it.base, colors.folders.getValue(it)) }
  }

  @Test
  fun dynamicSchemeDrivesTheRoles() {
    val forest = lightColorScheme(primary = Color(0xFF3D7A4F), surface = Color(0xFFF6FBF3))
    val (scheme, colors) = plainTubeSchemes(dark = false, dynamicScheme = forest)
    assertEquals(forest, scheme)
    assertTrue(colors.dynamic)
    assertEquals(forest.primary, colors.primary)
    assertEquals(forest.surface, colors.bg)
    assertNotEquals(DefaultLightColors.mark1, colors.mark1)
  }

  @Test
  fun harmonisedFolderColoursMoveTowardThePrimaryHueByAtMost15Degrees() {
    val primary = Color(0xFF3D7A4F)
    val primaryHue = Hct.fromInt(primary.toArgb()).hue
    FolderColor.entries.forEach { folder ->
      val before = Hct.fromInt(folder.base.toArgb())
      val after = Hct.fromInt(harmonizeToward(folder.base, primary).toArgb())
      val moved = hueDistance(before.hue, after.hue)
      assertTrue("${folder.label} moved $moved", moved <= 15.5)
      assertTrue(
        "${folder.label} did not get closer",
        hueDistance(after.hue, primaryHue) <= hueDistance(before.hue, primaryHue) + 0.5,
      )
      assertEquals(before.tone, after.tone, 1.0)
    }
  }

  private fun hueDistance(a: Double, b: Double): Double {
    val d = abs(a - b) % 360.0
    return min(d, 360.0 - d)
  }
}
