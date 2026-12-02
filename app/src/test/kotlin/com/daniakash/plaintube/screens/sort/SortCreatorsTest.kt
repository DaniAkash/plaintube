package com.daniakash.plaintube.screens.sort

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.SortCreators
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.currentSettings
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.membership
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.testGraph
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SortCreatorsTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph

  @After fun close() = graph.library.close()

  private fun launch(vararg creators: String, folders: List<String> = listOf("Curiosity", "Code")) {
    graph = testGraph(folder.root)
    graph.seedCreators(*creators)
    graph.seedFolders(*folders.toTypedArray())
    compose.setContent { TestApp(graph, start = SortCreators) }
  }

  private fun fileInto(folder: String) =
    compose.onNode(hasText(folder) and hasRole(Role.Button)).performScrollTo().performClick()

  private fun tap(key: String) = compose.onNodeWithText(key).performClick()

  private fun progress(text: String) = compose.awaitNode(hasContentDescription(text))

  @Test
  fun fileSkipUndoAndFinishLater() {
    launch("Alpha", "Beta", "Cobalt", "Delta")
    compose.awaitNode(isHeading("Where does Alpha go?"))
    progress("0 of 4 filed")
    compose.onNodeWithText("Undo").assertIsNotEnabled()

    fileInto("Curiosity")
    compose.awaitNode(isHeading("Where does Beta go?"))
    progress("1 of 4 filed")

    tap("Skip this one")
    compose.awaitNode(isHeading("Where does Cobalt go?"))

    fileInto("Code")
    compose.awaitNode(isHeading("Where does Delta go?"))
    assertEquals(mapOf("Curiosity" to listOf("Alpha"), "Code" to listOf("Cobalt")), graph.membership())

    compose.onNodeWithText("Undo").assertIsEnabled()
    tap("Undo")
    compose.awaitNode(isHeading("Where does Cobalt go?"))
    assertEquals(mapOf("Curiosity" to listOf("Alpha"), "Code" to emptyList<String>()), graph.membership())

    tap("Finish later")
    compose.awaitNode(isHeading("That is enough for now"))
    compose
      .onNodeWithText("3 creators stayed unsorted. Find them in Library when you want to file them.")
      .assertExists()
    assertEquals(mapOf("Curiosity" to listOf("Alpha"), "Code" to emptyList<String>()), graph.membership())

    compose.onNodeWithText("Open my library").performClick()
    compose.waitUntil(5_000) { graph.currentSettings().onboarded }
    compose.awaitNode(hasText("Home") and hasRole(Role.Tab))
  }

  @Test
  fun filingEveryoneEndsTheDeck() {
    launch("Alpha")
    compose.awaitNode(isHeading("Where does Alpha go?"))
    fileInto("Code")
    compose.awaitNode(isHeading("Everyone has a folder"))
    assertTrue(graph.membership().getValue("Code") == listOf("Alpha"))
  }

  @Test
  fun aNewFolderBecomesATarget() {
    launch("Alpha")
    compose.awaitNode(isHeading("Where does Alpha go?"))
    compose.onNodeWithText("New folder").performScrollTo().performClick()
    compose.awaitNode(isHeading("New folder"))
  }

  @Test
  fun theActionsStayOnScreenWhateverTheNumberOfFolders() {
    launch("Alpha", "Beta", folders = (1..12).map { "Folder $it" })
    compose.awaitNode(isHeading("Where does Alpha go?"))
    listOf("Undo", "Skip this one", "Finish later").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    compose.onNode(hasText("Folder 12") and hasRole(Role.Button)).performScrollTo()
    listOf("Undo", "Skip this one", "Finish later").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    tap("Skip this one")
    compose.awaitNode(isHeading("Where does Beta go?"))
  }
}
