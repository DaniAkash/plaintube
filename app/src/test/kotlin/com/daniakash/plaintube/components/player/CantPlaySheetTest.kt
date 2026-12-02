package com.daniakash.plaintube.components.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.components.sheets.SheetContent
import com.daniakash.plaintube.components.sheets.SheetLayer
import com.daniakash.plaintube.components.sheets.Sheets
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

  @Test
  fun aPlayerErrorOpensTheSheetAndHandsTheVideoOff() {
    val opened = mutableListOf<String>()
    var errorCode by mutableStateOf<Int?>(null)
    compose.setContent {
      PlainTubeTheme {
        var sheet by remember { mutableStateOf<SheetContent?>(null) }
        val sheets = remember { Sheets(open = { sheet = it }, close = { sheet = null }) }
        Box {
          CantPlayPrompt(
            videoId = "xxxxxxxxxx0",
            errorCode = errorCode,
            sheets = sheets,
            onOpenInYouTube = { opened += it },
            onClear = { errorCode = null },
          )
          SheetLayer(sheet, onDismiss = sheets.close)
        }
      }
    }

    compose.onAllNodesWithText("This video can't play here").assertCountEquals(0)
    errorCode = 100
    compose.onNodeWithText("This video can't play here").assertIsDisplayed()
    compose.onNodeWithText("This video was removed or made private.").assertIsDisplayed()
    compose.onNodeWithText("Open in the YouTube app").performClick()
    compose.waitUntil { compose.onAllNodesWithText("This video can't play here").fetchSemanticsNodes().isEmpty() }
    assertEquals(listOf("xxxxxxxxxx0"), opened)
    assertEquals(null, errorCode)
  }
}
