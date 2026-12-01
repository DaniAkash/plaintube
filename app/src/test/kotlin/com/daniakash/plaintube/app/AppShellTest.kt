package com.daniakash.plaintube.app

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShellTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

  private fun tab(name: String) =
    compose.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

  private fun launch(start: Route = Home) {
    compose.setContent {
      PlainTubeTheme {
        AppShell(start = start, dark = false, onToggleTheme = {}) { route ->
          val nav = LocalNavigator.current
          val sheets = LocalSheets.current
          if (route == History) {
            Key("Clear history", onClick = { sheets.open { Text("Clear your history?") } })
          } else {
            PlaceholderRoute(route, nav, onFinishOnboarding = { nav.setRoot(Home) })
          }
        }
      }
    }
  }

  private fun pressBack() {
    compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    compose.waitForIdle()
  }

  @Test
  fun tabsSwitchByName() {
    launch()
    tab("Home").assertIsSelected()
    tab("Folders").performClick()
    tab("Folders").assertIsSelected()
    tab("Home").assertIsNotSelected()
    compose.onNodeWithText("Open a folder").assertIsDisplayed()
  }

  @Test
  fun pushedScreensShowBackAndTitle() {
    launch()
    tab("Library").performClick()
    compose.onNodeWithText("History").performClick()
    compose.onNodeWithContentDescription("Back").assertIsDisplayed()
    tab("Library").assertIsSelected()
    compose.onNodeWithContentDescription("Back").performClick()
    compose.onNodeWithContentDescription("Search your library").assertIsDisplayed()
  }

  @Test
  fun backClosesTheSheetThenPopsThenGoesHome() {
    launch()
    tab("Library").performClick()
    compose.onNodeWithText("History").performClick()
    compose.onNodeWithText("Clear history").performClick()
    compose.onNodeWithText("Clear your history?").assertIsDisplayed()

    pressBack()
    compose.onNodeWithText("Clear your history?").assertDoesNotExist()
    compose.onNodeWithText("Clear history").assertIsDisplayed()

    pressBack()
    compose.onNodeWithText("Clear history").assertDoesNotExist()
    tab("Library").assertIsSelected()

    pressBack()
    tab("Home").assertIsSelected()

    pressBack()
    assertTrue(compose.activity.isFinishing)
  }

  @Test
  fun onboardingWalksToHome() {
    launch(start = Welcome)
    tab("Home").assertDoesNotExist()
    listOf("Get started", "Agree and continue", "I have my export", "Read my export", "Continue", "Import", "Continue")
      .forEach { compose.onNodeWithText(it).performClick() }
    compose.onNodeWithText("Finish").performClick()
    tab("Home").assertIsSelected()
  }

  @Test
  fun backOrderIsInnermostFirst() {
    val deep = listOf(Library, History)
    assertEquals(BackAction.CloseSheet, backAction(sheetOpen = true, playerExpanded = true, stack = deep))
    assertEquals(BackAction.DockPlayer, backAction(sheetOpen = false, playerExpanded = true, stack = deep))
    assertEquals(BackAction.Pop, backAction(sheetOpen = false, playerExpanded = false, stack = deep))
    assertEquals(BackAction.GoHome, backAction(sheetOpen = false, playerExpanded = false, stack = listOf(Library)))
    assertEquals(BackAction.Exit, backAction(sheetOpen = false, playerExpanded = false, stack = listOf(Home)))
    assertEquals(BackAction.Exit, backAction(sheetOpen = false, playerExpanded = false, stack = listOf(Welcome)))
  }

  @Test
  fun tabDirectionFollowsTabOrder() {
    assertEquals(1, tabDirection(Home, Library))
    assertEquals(-1, tabDirection(Playlists, Folders))
    assertEquals(1, tabDirection(History, Home))
    assertEquals(Library, activeTab(listOf(Library, History)))
  }
}
