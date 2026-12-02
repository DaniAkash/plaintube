package com.daniakash.plaintube.screens.namefolders

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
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
import com.daniakash.plaintube.app.NameFolders
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.folderNames
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.testGraph
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NameFoldersTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta", "Gamma")
    compose.setContent { TestApp(graph, start = NameFolders) }
    compose.awaitNode(hasText("Sort 3 channels"))
  }

  private val field = hasSetTextAction() and hasContentDescription("Folder name")

  @Test
  fun startersAndTypedNamesBecomeFolders() {
    launch()
    compose.onNodeWithText("Sort 3 channels").assertIsNotEnabled()
    compose.onNode(hasText("Curiosity") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasText("0 channels, 0 videos"))
    compose.onNode(hasText("Curiosity") and hasRole(Role.Tab)).assertDoesNotExist()

    compose.onNode(field).performTextInput("Late night")
    compose.onNode(hasText("Add") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("Late night"))
    assertEquals(listOf("Curiosity", "Late night"), graph.folderNames())
    compose.onNodeWithText("Sort 3 channels").assertIsEnabled()

    compose.onNodeWithText("Sort 3 channels").performClick()
    compose.awaitNode(isHeading("Where does Alpha go?"))
  }

  @Test
  fun folderNamesStopAtTwentyEightCharacters() {
    launch()
    compose.onNode(field).performTextInput("A folder name that keeps going and going")
    compose.onNode(field).assertTextEquals("A folder name that keeps goi")
    compose.onNode(hasText("Add") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.awaitNode(hasText("A folder name that keeps goi"))
    assertEquals(listOf("A folder name that keeps goi"), graph.folderNames())
  }
}
