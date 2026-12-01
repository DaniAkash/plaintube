package com.daniakash.plaintube.components.folder

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.AppShell
import com.daniakash.plaintube.app.Folders
import com.daniakash.plaintube.app.LocalAppGraph
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.folderNames
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NewFolderSheetTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph

  @After fun close() = graph.library.close()

  private fun launch() {
    graph = testGraph(folder.root)
    compose.setContent {
      PlainTubeTheme(darkTheme = false, useWallpaperColors = false) {
        CompositionLocalProvider(LocalAppGraph provides graph) {
          AppShell(start = Folders, dark = false, onToggleTheme = {}) {
            Key("Make a folder", onClick = rememberOpenNewFolder())
          }
        }
      }
    }
  }

  @Test
  fun createsANamedColouredFolderAndUndoRemovesIt() {
    launch()
    compose.onNodeWithText("Make a folder").performClick()
    compose.awaitNode(isHeading("New folder"))
    compose.onNodeWithText("Create folder").assertIsNotEnabled()

    compose.onNode(hasSetTextAction() and hasContentDescription("Folder name")).performTextInput("Sunday mornings")
    compose.onNode(hasContentDescription("Sky") and hasRole(Role.RadioButton)).performClick()
    compose.onNode(hasContentDescription("Sky") and hasRole(Role.RadioButton)).assertIsSelected()
    compose.onNodeWithText("Create folder").performScrollTo().assertIsEnabled().performClick()

    compose.awaitNode(hasText("Sunday mornings is ready"))
    val created = runBlocking { graph.library.folders().observeSummaries().first().single().folder }
    assertEquals("Sunday mornings" to "Sky", created.name to created.color)

    compose.onNode(hasText("Undo") and hasRole(Role.Button)).performClick()
    compose.waitUntil(5_000) { graph.folderNames().isEmpty() }
    compose.onNodeWithText("Sunday mornings is ready").assertDoesNotExist()
  }

  @Test
  fun cancelLeavesNoFolder() {
    launch()
    compose.onNodeWithText("Make a folder").performClick()
    compose.awaitNode(isHeading("New folder"))
    compose.onNodeWithText("Cancel").performScrollTo().performClick()
    compose.waitForIdle()
    compose.onNode(isHeading("New folder")).assertDoesNotExist()
    assertEquals(emptyList<String>(), graph.folderNames())
  }
}
