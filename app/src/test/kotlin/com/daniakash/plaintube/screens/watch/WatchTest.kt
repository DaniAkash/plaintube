package com.daniakash.plaintube.screens.watch

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.FolderDetail
import com.daniakash.plaintube.app.Route
import com.daniakash.plaintube.components.player.EmbedPlayer
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.playerPlays
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testPlayer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class WatchTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val plays = mutableListOf<PlayRequest>()

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch(player: Lazy<EmbedPlayer>? = null, start: (Long) -> Route) {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val (curiosity) = graph.seedFolders("Curiosity")
    graph.file(curiosity, 0, 1)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    graph.seedVideo("b1bbbbbbbbb", "Bread", "UCtest1", at = 200, seconds = 100)
    graph.seedVideo("a2aaaaaaaaa", "Orbits", "UCtest0", at = 100, seconds = 100)
    compose.setContent { TestApp(graph, start = start(curiosity), player = player, onPlay = { plays += it }) }
  }

  private val player by lazy { testPlayer(compose.activity) }

  private fun history(): List<String> = runBlocking { graph.library.history().observe().first().map { it.videoId } }

  @Test
  fun aFolderQueuePlaysInOrderAndStepsWithinIt() {
    launch(player) { FolderDetail(it) }
    compose.awaitNode(hasText("Play all") and hasClickAction())
    compose.onNodeWithText("Play all").performClick()

    compose.awaitNode(isHeading("Rockets"))
    compose.playerPlays(player, "a1aaaaaaaaa")
    compose.onNodeWithText("1 of 3", substring = true).assertExists()
    compose.onNode(isHeading("Next in Curiosity")).assertExists()

    compose.onNodeWithContentDescription("Next video").performClick()
    compose.awaitNode(isHeading("Bread"))
    compose.playerPlays(player, "b1bbbbbbbbb")
    compose.onNodeWithText("2 of 3", substring = true).assertExists()
    compose.onNodeWithContentDescription("Previous video").performClick()
    compose.awaitNode(isHeading("Rockets"))

    compose.onNode(hasText("Orbits") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.awaitNode(isHeading("Orbits"))
    compose.onNodeWithContentDescription("Next video").assertIsNotEnabled()
    compose.playerPlays(player, "a2aaaaaaaaa")
    compose.waitUntil(5_000) { history().toSet() == setOf("a1aaaaaaaaa", "b1bbbbbbbbb", "a2aaaaaaaaa") }
    assertEquals("a2aaaaaaaaa", history().first())
  }

  @Test
  fun oneVideoOffersMoreFromItsFolderAndPlayNextStartsAQueue() {
    launch { Creator("UCtest0") }
    compose.awaitNode(hasText("Rockets") and hasRole(Role.Button))
    compose.onNode(hasText("Rockets") and hasRole(Role.Button)).performClick()

    compose.awaitNode(isHeading("More in Curiosity"))
    compose.awaitNode(hasContentDescription("Play next"))
    compose.onAllNodesWithContentDescription("Play next").onFirst().performScrollTo().performClick()

    compose.awaitNode(hasText("Plays next, 2 of 2"))
    compose.awaitNode(isHeading("Next in your queue"))
    compose.onNodeWithText("1 of 2", substring = true).assertExists()
  }

  @Test
  fun moreFromTheFolderLeavesOutHiddenChannels() {
    launch { Creator("UCtest0") }
    compose.awaitNode(hasText("Rockets") and hasRole(Role.Button))
    compose.onNode(hasText("Rockets") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("More in Curiosity"))
    compose.awaitNode(hasText("Bread") and hasRole(Role.Button))

    runBlocking { graph.library.library().setHidden("UCtest1", true) }
    compose.waitUntil(5_000) {
      compose.onAllNodes(hasText("Bread") and hasRole(Role.Button)).fetchSemanticsNodes().isEmpty()
    }
    compose.onNode(isHeading("More in Curiosity")).assertExists()
  }

  @Test
  fun backDocksThePlayerBeforeItLeavesTheScreenAndCloseStopsIt() {
    launch { Creator("UCtest0") }
    compose.awaitNode(hasText("Rockets") and hasRole(Role.Button))
    compose.onNode(hasText("Rockets") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("More in Curiosity"))

    compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    compose.awaitNode(hasContentDescription("Expand player"))
    compose.onNode(isHeading("More in Curiosity")).assertDoesNotExist()
    compose.onNode(isHeading("Alpha")).assertExists()

    compose.onAllNodesWithContentDescription("Expand player").onFirst().performClick()
    compose.awaitNode(isHeading("More in Curiosity"))
    compose.onNodeWithContentDescription("Dock the player").performClick()
    compose.awaitNode(hasContentDescription("Expand player"))

    compose.onNodeWithContentDescription("Close player").performClick()
    compose.waitUntil(5_000) {
      compose.onAllNodes(hasContentDescription("Video player")).fetchSemanticsNodes().isEmpty()
    }
    compose.onNode(isHeading("Alpha")).assertExists()
    assertEquals(listOf("a1aaaaaaaaa"), plays.map { it.videoIds.single() })
  }

  @Test
  fun aSnackbarSitsAboveTheDockedPlayer() {
    launch { Creator("UCtest0") }
    compose.awaitNode(hasText("Rockets") and hasRole(Role.Button))
    compose.onNode(hasText("Rockets") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("More in Curiosity"))
    compose.awaitNode(hasContentDescription("Play next"))
    compose.onAllNodesWithContentDescription("Play next").onFirst().performScrollTo().performClick()
    compose.onNodeWithContentDescription("Dock the player").performClick()
    compose.awaitNode(hasContentDescription("Expand player"))
    compose.onNodeWithContentDescription("Next video").assertExists()

    compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Remove"))
    compose.onNode(hasText("Remove")).performClick()
    compose.awaitNode(isHeading("Remove Alpha?"))
    compose.onAllNodes(hasText("Remove") and hasRole(Role.Button)).onLast().performClick()
    compose.awaitNode(hasText("Alpha removed"))

    val snack = compose.onNodeWithText("Alpha removed").fetchSemanticsNode().boundsInRoot
    val player = compose.onNodeWithContentDescription("Video player").fetchSemanticsNode().boundsInRoot
    assertTrue("snackbar ${snack.bottom} is above the player ${player.top}", snack.bottom <= player.top)
  }
}
