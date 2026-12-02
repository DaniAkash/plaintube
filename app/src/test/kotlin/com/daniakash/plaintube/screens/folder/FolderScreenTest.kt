package com.daniakash.plaintube.screens.folder

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.FolderDetail
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.dockPlayer
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.folderNames
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.membership
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class FolderScreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val plays = mutableListOf<PlayRequest>()

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta", "Gamma")
    val (curiosity) = graph.seedFolders("Curiosity")
    graph.file(curiosity, 0, 1)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    graph.seedVideo("b1bbbbbbbbb", "Bread", "UCtest1", at = 200, seconds = 500)
    graph.seedVideo("c1ccccccccc", "Elsewhere", "UCtest2", at = 400, seconds = 50)
    compose.setContent { TestApp(graph, start = FolderDetail(curiosity), onPlay = { plays += it }) }
    compose.awaitNode(isHeading("Curiosity"))
  }

  private fun tap(text: String, role: Role = Role.Button) =
    compose.onNode(hasText(text) and hasRole(role)).performScrollTo().performClick()

  private fun lastQueue() = plays.last().videoIds

  @Test
  fun sortChipsAndCreatorFilterShapeWhatPlays() {
    launch()
    compose.onNodeWithText("2 channels, 2 videos, 10 min").assertExists()
    tap("Play all")
    compose.dockPlayer()
    assertEquals(listOf("a1aaaaaaaaa", "b1bbbbbbbbb"), lastQueue())
    assertEquals("Curiosity", plays.last().label)

    tap("Oldest", Role.Tab)
    tap("Queue all")
    assertEquals(listOf("b1bbbbbbbbb", "a1aaaaaaaaa"), lastQueue())

    tap("Longest", Role.Tab)
    tap("Queue all")
    assertEquals(listOf("b1bbbbbbbbb", "a1aaaaaaaaa"), lastQueue())

    tap("Alpha", Role.Tab)
    tap("Queue all")
    assertEquals(listOf("a1aaaaaaaaa"), lastQueue())

    tap("Alpha", Role.Tab)
    tap("Shuffle")
    assertEquals(setOf("a1aaaaaaaaa", "b1bbbbbbbbb"), lastQueue().toSet())
    assertEquals("Curiosity, shuffled", plays.last().label)
  }

  @Test
  fun editAddsRemovesCreatorsAndRenames() {
    launch()
    compose.onNodeWithContentDescription("Edit folder").performClick()
    compose.awaitNode(hasText("Gamma") and hasRole(Role.Checkbox))
    compose.onNode(hasText("Alpha") and hasRole(Role.Checkbox)).assertIsOn()
    compose.onNode(hasText("Gamma") and hasRole(Role.Checkbox)).assertIsOff().performClick()
    compose.onNode(hasText("Alpha") and hasRole(Role.Checkbox)).performClick()
    compose.waitUntil(5_000) { graph.membership()["Curiosity"] == listOf("Beta", "Gamma") }

    val field = compose.onNode(hasSetTextAction() and hasContentDescription("Folder name"))
    field.performScrollTo().performTextClearance()
    field.performTextInput("Big ideas")
    tap("Done")
    compose.awaitNode(isHeading("Big ideas"))
    assertEquals(listOf("Big ideas"), graph.folderNames())
  }

  @Test
  fun aHiddenChannelLeavesTheFolderUntilShownAgainEvenWhenTheFolderIsEdited() {
    launch()
    compose.awaitNode(hasText("Beta") and hasRole(Role.Tab))
    runBlocking { graph.library.library().setHidden("UCtest1", true) }
    compose.awaitNode(hasText("1 channel, 1 video", substring = true))
    compose.onNode(hasText("Beta") and hasRole(Role.Tab)).assertDoesNotExist()

    compose.onNodeWithContentDescription("Edit folder").performClick()
    compose.awaitNode(hasText("Gamma") and hasRole(Role.Checkbox))
    compose.onNode(hasText("Beta") and hasRole(Role.Checkbox)).assertDoesNotExist()
    compose.onNode(hasText("Gamma") and hasRole(Role.Checkbox)).performClick()
    compose.onNode(hasText("Alpha") and hasRole(Role.Checkbox)).performClick()
    compose.waitUntil(5_000) { graph.membership()["Curiosity"] == listOf("Gamma") }
    tap("Done")

    runBlocking { graph.library.library().setHidden("UCtest1", false) }
    compose.awaitNode(hasText("Beta") and hasRole(Role.Tab))
    compose.waitUntil(5_000) { graph.membership()["Curiosity"] == listOf("Beta", "Gamma") }
  }

  @Test
  fun deletingTheFolderKeepsItsCreators() {
    launch()
    compose.onNodeWithContentDescription("Edit folder").performClick()
    compose.awaitNode(hasText("Delete") and hasRole(Role.Button))
    tap("Delete")
    compose.awaitNode(hasText("Its channels stay in your library."))
    compose.onAllNodes(hasText("Delete") and hasRole(Role.Button)).onLast().performClick()
    compose.awaitNode(hasText("No folders yet"))
    assertEquals(emptyList<String>(), graph.folderNames())
    assertEquals(3, runBlocking { graph.library.creators().observeFollowed().first().size })
  }
}
