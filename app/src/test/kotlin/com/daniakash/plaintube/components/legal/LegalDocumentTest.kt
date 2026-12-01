package com.daniakash.plaintube.components.legal

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.legal.LegalDoc
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LegalDocumentTest {
  @get:Rule val compose = createComposeRule()

  private fun heading(text: String) =
    compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))

  @Test
  fun privacyPolicyLoadsWithItsHeadings() {
    var closed = 0
    compose.setContent {
      PlainTubeTheme {
        Column(Modifier.verticalScroll(rememberScrollState())) { LegalSheet(LegalDoc.Privacy, onClose = { closed++ }) }
      }
    }

    heading("PlainTube privacy policy").assertIsDisplayed()
    heading("PlainTube uses YouTube API Services").assertExists()
    heading("Deleting your data").assertExists()
    compose.onNodeWithText("Close").performScrollTo().performClick()
    assertEquals(1, closed)
  }

  @Test
  fun termsLoadWithTheYouTubeClause() {
    compose.setContent { PlainTubeTheme { Column { LegalDocument(LegalDoc.Terms) } } }

    heading("PlainTube terms of use").assertIsDisplayed()
    heading("YouTube's Terms apply").assertExists()
    compose
      .onNodeWithText("By using PlainTube, you agree to be bound by the YouTube Terms of Service.", substring = true)
      .assertExists()
  }
}
