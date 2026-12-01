package com.daniakash.plaintube.components.player

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.playback.playerErrorReason
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CantPlaySheetTest {
  @get:Rule val compose = createComposeRule()

  @Test
  fun explainsAndOffersTheYouTubeApp() {
    val taps = mutableListOf<String>()
    compose.setContent {
      PlainTubeTheme {
        Column {
          CantPlaySheet(playerErrorReason(150), onOpenInYouTube = { taps += "youtube" }, onClose = { taps += "close" })
        }
      }
    }

    compose.onNodeWithText("This video can't play here").assertIsDisplayed()
    compose.onNodeWithText("Its owner doesn't allow it to play in other apps.").assertIsDisplayed()
    compose.onNodeWithText("Open in the YouTube app").performClick()
    compose.onNodeWithText("Close").performClick()
    assertEquals(listOf("youtube", "close"), taps)
  }
}
