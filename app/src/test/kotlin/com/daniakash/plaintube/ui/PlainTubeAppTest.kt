package com.daniakash.plaintube.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlainTubeAppTest {
  @get:Rule val compose = createComposeRule()

  @Test
  fun showsTheAppName() {
    compose.setContent { PlainTubeTheme { PlainTubeApp() } }

    compose.onNodeWithText("PlainTube").assertIsDisplayed()
  }
}
