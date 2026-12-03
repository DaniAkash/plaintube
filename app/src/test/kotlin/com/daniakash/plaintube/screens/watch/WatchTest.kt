package com.daniakash.plaintube.screens.watch

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.FolderDetail
import com.daniakash.plaintube.app.Route
import com.daniakash.plaintube.components.player.EmbedPlayer
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.PlaybackState
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.awaitSavedQueue
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.playerPlays
import com.daniakash.plaintube.testing.playerReports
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
    graph.seedCreators("Alpha", "Beta", "Gamma")
    val (curiosity) = graph.seedFolders("Curiosity")
    graph.file(curiosity, 0, 1)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    graph.seedVideo("b1bbbbbbbbb", "Bread", "UCtest1", at = 200, seconds = 100)
    graph.seedVideo("a2aaaaaaaaa", "Orbits", "UCtest0", at = 100, seconds = 100)
    graph.seedVideo("g1ggggggggg", "Loose", "UCtest2", at = 2_000, seconds = 100)
    compose.setContent { TestApp(graph, start = start(curiosity), player = player, onPlay = { plays += it }) }
  }

  private val player by lazy { testPlayer(compose.activity) }

  private fun tab(name: String) = compose.onNode(hasText(name) and hasRole(Role.Tab))

  /** Folder tabs appear once the library has been asked where the video is filed. */
  private fun openTab(name: String) {
    compose.awaitNode(hasText(name) and hasRole(Role.Tab))
    tab(name).performClick()
  }

  /** The watch view's one scrolling column, which always holds the row of tabs. */
  private fun column() = compose.onNode(hasScrollToNodeAction() and hasAnyDescendant(hasContentDescription("Lists")))

  private fun listItem(matcher: SemanticsMatcher): SemanticsNodeInteraction {
    column().performScrollToNode(matcher)
    return compose.onNode(matcher)
  }

  private fun tapInList(title: String) = listItem(hasText(title) and hasRole(Role.Button)).performClick()

  private fun play(title: String) {
    compose.awaitNode(hasText(title) and hasRole(Role.Button))
    compose.onNode(hasText(title) and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading(title))
    compose.awaitNode(hasRole(Role.Tab) and isSelected())
  }

  private fun history(): List<String> = runBlocking { graph.library.history().observe().first().map { it.videoId } }

  @Test
  fun aFolderQueuePlaysInOrderAndStepsWithinIt() {
    launch(player) { FolderDetail(it) }
    compose.awaitNode(hasText("Play all") and hasClickAction())
    compose.onNodeWithText("Play all").performClick()

    compose.awaitNode(isHeading("Rockets"))
    compose.playerPlays(player, "a1aaaaaaaaa")
    compose.onNodeWithText(", 1 of 3", substring = true).assertExists()
    tab("Queue").assertIsSelected()

    compose.onNodeWithContentDescription("Next video").performClick()
    compose.awaitNode(isHeading("Bread"))
    compose.playerPlays(player, "b1bbbbbbbbb")
    compose.onNodeWithText(", 2 of 3", substring = true).assertExists()
    compose.onNodeWithContentDescription("Previous video").performClick()
    compose.awaitNode(isHeading("Rockets"))

    tapInList("Orbits")
    compose.awaitNode(isHeading("Orbits"))
    compose.onNodeWithContentDescription("Next video").assertIsNotEnabled()
    compose.playerPlays(player, "a2aaaaaaaaa")
    compose.waitUntil(5_000) { history().toSet() == setOf("a1aaaaaaaaa", "b1bbbbbbbbb", "a2aaaaaaaaa") }
    assertEquals("a2aaaaaaaaa", history().first())
  }

  @Test
  fun addingAVideoKeepsTheListAndTheQueueGetsItsOwnTab() {
    launch { Creator("UCtest0") }
    play("Rockets")
    tab("Alpha").assertIsSelected()
    compose.awaitNode(hasText("Curiosity") and hasRole(Role.Tab))
    tab("Queue").assertDoesNotExist()

    compose.awaitNode(hasContentDescription("Add to queue: Orbits"))
    listItem(hasContentDescription("Add to queue: Orbits")).performClick()
    compose.awaitNode(hasText("Plays last, 2 of 2"))
    tab("Alpha").assertIsSelected()
    tab("Queue").assertIsNotSelected().assertIsDisplayed()
    compose.onNodeWithText("1 of 2", substring = true).assertExists()
    compose.awaitNode(hasText("In queue, 2 of 2"))

    openTab("Curiosity")
    compose.awaitNode(hasContentDescription("Add to queue: Bread"))
    listItem(hasContentDescription("Add to queue: Bread")).performClick()
    compose.awaitNode(hasText("Plays last, 3 of 3"))
    listItem(hasContentDescription("Remove from queue: Orbits")).performClick()
    compose.awaitNode(hasText("Removed from the queue"))
    compose.awaitSavedQueue(graph) { it?.ids == listOf("a1aaaaaaaaa", "b1bbbbbbbbb") }
  }

  @Test
  fun aFoldersListLeavesOutHiddenChannels() {
    launch { Creator("UCtest0") }
    play("Rockets")
    openTab("Curiosity")
    compose.awaitNode(hasText("Bread") and hasRole(Role.Button))

    runBlocking { graph.library.library().setHidden("UCtest1", true) }
    compose.waitUntil(5_000) {
      compose.onAllNodes(hasText("Bread") and hasRole(Role.Button)).fetchSemanticsNodes().isEmpty()
    }
    tab("Curiosity").assertIsSelected()
  }

  @Test
  fun theQueueTabJumpsAndRemovesWithUndo() {
    launch(player) { FolderDetail(it) }
    compose.awaitNode(hasText("Play all") and hasClickAction())
    compose.onNodeWithText("Play all").performClick()
    compose.playerPlays(player, "a1aaaaaaaaa")
    compose.awaitNode(hasContentDescription("Remove Bread from queue"))
    listItem(hasContentDescription("Remove Bread from queue")).performClick()
    compose.awaitNode(hasText("Removed from the queue"))
    compose.awaitSavedQueue(graph) { it?.ids == listOf("a1aaaaaaaaa", "a2aaaaaaaaa") }
    compose.onNode(hasText("Undo") and hasRole(Role.Button)).performClick()
    compose.awaitSavedQueue(graph) { it?.ids == listOf("a1aaaaaaaaa", "b1bbbbbbbbb", "a2aaaaaaaaa") }

    tapInList("Orbits")
    compose.awaitNode(hasText("Skipped 1 video"))
    compose.playerPlays(player, "a2aaaaaaaaa")
    compose.awaitNode(hasText("Bread") and hasText("Skipped"))
    compose.awaitNode(hasText("Rockets") and hasText("Skipped"))
  }

  @Test
  fun theListBeingReadWaitsWhenAnotherChannelsVideoStarts() {
    launch(player) { Creator("UCtest0") }
    play("Rockets")
    compose.playerPlays(player, "a1aaaaaaaaa")
    openTab("Curiosity")
    compose.awaitNode(hasContentDescription("Add to queue: Bread"))
    listItem(hasContentDescription("Add to queue: Bread")).performClick()
    openTab("Alpha")
    compose.awaitNode(hasText("Orbits") and hasRole(Role.Button))

    compose.playerReports(player, PlaybackState.Ended)
    compose.awaitNode(isHeading("Bread"))
    compose.awaitNode(hasText("Now playing Beta"))
    tab("Alpha").assertIsSelected()
    compose.onNode(hasText("Orbits") and hasRole(Role.Button)).assertExists()

    compose.onNodeWithText("Show its videos").performClick()
    compose.awaitNode(hasText("Beta") and hasRole(Role.Tab))
    tab("Beta").assertIsSelected()
    compose.onNodeWithText("Now playing Beta").assertDoesNotExist()
  }

  @Test
  fun aChannelInNoFolderCanBeFiledFromItsTab() {
    launch { Creator("UCtest2") }
    play("Loose")
    openTab("No folder")
    compose.awaitNode(hasText("Not in a folder"))
    compose.onNodeWithText("Add Gamma to a folder to see that folder's videos here.").assertExists()
    compose.onNode(hasText("Curiosity") and hasRole(Role.Tab)).performClick()

    compose.awaitNode(hasText("Added to Curiosity"))
    compose.awaitNode(hasText("Curiosity") and hasRole(Role.Tab) and isSelected())
    compose.awaitNode(hasText("Bread") and hasRole(Role.Button))
    compose.onNode(hasText("Undo") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("No folder") and hasRole(Role.Tab))
  }

  @Test
  fun everyListIsReadToItsEndAndKeepsItsPlace() {
    launch { Creator("UCtest2") }
    (1..150).forEach { graph.seedVideo("g%010d".format(it), "Gem $it", "UCtest2", at = 1_000L - it, seconds = 60) }
    play("Loose")
    openTab("Gamma")
    compose.awaitNode(hasText("Gem 1") and hasRole(Role.Button))
    column().performScrollToNode(hasText("Gem 45"))
    compose.waitForIdle()
    compose.awaitNode(hasText("Gem 45") and hasRole(Role.Button))

    compose.onNode(hasText("No folder") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasText("Not in a folder"))
    compose.onNode(hasText("Gamma") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasText("Gem 45") and hasRole(Role.Button))

    listOf("Gem 90", "Gem 150").forEach { title ->
      compose.waitUntil(5_000) { runCatching { column().performScrollToNode(hasText(title)) }.isSuccess }
    }
    compose.onNode(hasText("Gem 150") and hasRole(Role.Button)).assertExists()
  }

  @Test
  fun backDocksThePlayerBeforeItLeavesTheScreenAndCloseStopsIt() {
    launch { Creator("UCtest0") }
    compose.awaitNode(hasText("Rockets") and hasRole(Role.Button))
    compose.onNode(hasText("Rockets") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("Rockets"))

    compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    compose.awaitNode(hasContentDescription("Expand player"))
    compose.onNode(isHeading("Rockets")).assertDoesNotExist()
    compose.onNode(isHeading("Alpha")).assertExists()

    compose.onAllNodesWithContentDescription("Expand player").onFirst().performClick()
    compose.awaitNode(isHeading("Rockets"))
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
    compose.awaitNode(isHeading("Rockets"))
    compose.awaitNode(hasContentDescription("Add to queue: Orbits"))
    listItem(hasContentDescription("Add to queue: Orbits")).performClick()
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
