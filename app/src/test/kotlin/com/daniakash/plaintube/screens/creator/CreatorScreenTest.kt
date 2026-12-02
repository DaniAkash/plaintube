package com.daniakash.plaintube.screens.creator

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.Library
import com.daniakash.plaintube.modules.db.PlaylistEntity
import com.daniakash.plaintube.modules.db.addToPlaylist
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.membership
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class CreatorScreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val plays = mutableListOf<PlayRequest>()

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch(start: com.daniakash.plaintube.app.Route = Creator("UCtest0")) {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val (curiosity) = graph.seedFolders("Curiosity", "Code")
    graph.file(curiosity, 0)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    graph.seedVideo("a2aaaaaaaaa", "Saved one", "UCtest0", at = 200, seconds = 100)
    runBlocking {
      graph.library.playlists().upsert(PlaylistEntity("WL", "Watch later", "local", isWatchLater = true, position = 0))
      graph.library.addToPlaylist("WL", "a2aaaaaaaaa")
    }
    compose.setContent { TestApp(graph, start = start, onPlay = { plays += it }) }
  }

  private fun chip(name: String) = compose.onNode(hasText(name) and hasRole(Role.Tab))

  @Test
  fun foldersToggleAndVideosPlay() {
    launch()
    compose.awaitNode(isHeading("Alpha"))
    compose.onNodeWithText("UCtest0").assertExists()
    chip("Curiosity").assertIsSelected()
    chip("Code").assertIsNotSelected().performClick()
    compose.waitUntil(5_000) { graph.membership()["Code"] == listOf("Alpha") }
    chip("Curiosity").performClick()
    compose.waitUntil(5_000) { graph.membership()["Curiosity"] == emptyList<String>() }

    compose.onNode(hasText("Rockets") and hasRole(Role.Button)).performScrollTo().performClick()
    assertEquals(listOf("a1aaaaaaaaa"), plays.single().videoIds)
  }

  @Test
  fun removingACreatorKeepsWhatWasSaved() {
    launch(start = Library)
    compose.awaitNode(hasScrollToNodeAction())
    compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Alpha") and hasRole(Role.Button))
    compose.onNode(hasText("Alpha") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("Alpha"))
    compose.onNodeWithText("Remove").performScrollTo().performClick()
    compose.awaitNode(isHeading("Remove Alpha?"))
    compose.onAllNodes(hasText("Remove") and hasRole(Role.Button)).onLast().performClick()

    compose.awaitNode(hasText("Alpha removed"))
    compose.waitUntil(5_000) { runBlocking { graph.library.creators().get("UCtest0") } == null }
    runBlocking {
      assertNull(graph.library.videos().get("a1aaaaaaaaa"))
      assertNotNull(graph.library.videos().get("a2aaaaaaaaa"))
    }
    assertEquals(emptyList<String>(), graph.membership()["Curiosity"])
  }

  @Test
  fun hidingAChannelAndBringingItBackFromLibrary() {
    launch()
    compose.awaitNode(hasText("Hide") and hasRole(Role.Button))
    compose.onNode(hasText("Hide") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.awaitNode(hasText("Alpha hidden"))
    compose.awaitNode(hasText("Hidden from Home and folders."))
    compose.waitUntil(5_000) { runBlocking { graph.library.creators().get("UCtest0") }?.hidden == true }

    compose.onNode(hasText("Library") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasScrollToNodeAction())
    compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Show Alpha again"))
    compose.onNode(hasContentDescription("Show Alpha again")).performClick()
    compose.awaitNode(hasText("Alpha is back"))
    compose.waitUntil(5_000) { runBlocking { graph.library.creators().get("UCtest0") }?.hidden == false }
    compose.waitUntil(5_000) { compose.onAllNodes(isHeading("Hidden")).fetchSemanticsNodes().isEmpty() }
  }
}
