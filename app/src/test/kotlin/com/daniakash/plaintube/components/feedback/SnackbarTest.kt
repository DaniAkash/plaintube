package com.daniakash.plaintube.components.feedback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.ui.motion.TOAST_HOLD_MS
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SnackbarTest {
  @get:Rule val compose = createComposeRule()

  @Test
  fun aSnackbarStaysItsWholeHoldAfterItHasComeIn() {
    compose.mainClock.autoAdvance = false
    compose.setContent {
      PlainTubeTheme(darkTheme = false, useWallpaperColors = false) {
        var snack by remember { mutableStateOf<Snack?>(Snack("Saved plaintube-export.json", emptyList(), 1L)) }
        SnackbarLayer(snack, onDismiss = { snack = null })
      }
    }

    compose.mainClock.advanceTimeBy(ENTRANCE_MS + TOAST_HOLD_MS - 100)
    compose.onNodeWithText("Saved plaintube-export.json").assertExists()

    compose.mainClock.advanceTimeBy(1_000)
    compose.onNodeWithText("Saved plaintube-export.json").assertDoesNotExist()
  }

  private companion object {
    const val ENTRANCE_MS = 320L
  }
}
