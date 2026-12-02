package com.daniakash.plaintube.ui.theme

import androidx.activity.ComponentActivity
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemeTextTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun plainTextTakesTheThemesInkInLightAndDark() {
    var dark by mutableStateOf(false)
    val seen = mutableListOf<Pair<Color, Color>>()
    compose.setContent {
      PlainTubeTheme(darkTheme = dark, useWallpaperColors = false) {
        seen += LocalContentColor.current to plainTubeColors.text
      }
    }
    compose.runOnIdle { dark = true }
    compose.waitForIdle()
    assertEquals(DefaultLightColors.text to DefaultLightColors.text, seen.first())
    assertEquals(DefaultDarkColors.text to DefaultDarkColors.text, seen.last())
  }
}
