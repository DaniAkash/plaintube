package com.daniakash.plaintube.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.playback.PlaybackState
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.awaitSavedQueue
import com.daniakash.plaintube.testing.dockPlayer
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A queue of two from the folder Code, seen from a folder with two videos that are not in it. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class QueueFlowTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val player by lazy { testPlayer(compose.activity) }
  private val a = "a1aaaaaaaaa"
  private val b = "b1bbbbbbbbb"
  private val c = "c1ccccccccc"
  private val d = "d1ddddddddd"

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val (code, space) = graph.seedFolders("Code", "Space")
    graph.file(code, 0)
    graph.file(space, 1)
    graph.seedVideo(a, "Arrays", "UCtest0", at = 400, seconds = 100)
    graph.seedVideo(b, "Bytes", "UCtest0", at = 300, seconds = 100)
    graph.seedVideo(c, "Comets", "UCtest1", at = 200, seconds = 100)
    graph.seedVideo(d, "Dust", "UCtest1", at = 100, seconds = 100)
    compose.setContent { TestApp(graph, start = Folders, player = player) }
    openFolder("Code")
  }

  private fun launchWithQueue() {
    launch()
    tapKey("Play all")
    plays(a)
    compose.dockPlayer()
  }

  private fun openFolder(name: String) {
    compose.awaitNode(hasText(name) and hasRole(Role.Button))
    compose.onNode(hasText(name) and hasRole(Role.Button)).performScrollTo().performClick()
    compose.awaitNode(isHeading(name))
  }

  private fun openSpace() {
    compose.onNodeWithContentDescription("Back").performClick()
    openFolder("Space")
  }

  private fun tapKey(text: String) =
    compose.onNode(hasText(text) and hasRole(Role.Button)).performScrollTo().performClick()

  private fun tapVideo(title: String) {
    compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title) and hasRole(Role.Button))
    compose.onNode(hasText(title) and hasRole(Role.Button)).performClick()
  }

  private fun snack(action: String) = compose.onNode(hasText(action) and hasRole(Role.Button)).performClick()

  /** The video handed to the player plays, and its history row is written before the test goes on. */
  private fun plays(id: String) {
    compose.playerPlays(player, id)
    compose.waitUntil(5_000) { runBlocking { graph.library.history().observe().first() }.firstOrNull()?.videoId == id }
  }

  private fun awaitQueue(vararg ids: String, current: String) =
    compose.awaitSavedQueue(graph) { it?.ids == ids.toList() && it.current == current }

  @Test
  fun tappingAnotherVideoAddsItToTheEndAndUndoTakesItOut() {
    launchWithQueue()
    openSpace()
    tapVideo("Comets")
    compose.awaitNode(hasText("Added to the end, 3 of 3"))
    awaitQueue(a, b, c, current = a)
    compose.awaitNode(hasText("In queue, 3 of 3"))
    compose.onAllNodesWithContentDescription("Expand player").onFirst().assertExists()

    snack("Undo")
    awaitQueue(a, b, current = a)
    compose.onNodeWithText("In queue", substring = true).assertDoesNotExist()
  }

  @Test
  fun playNowMovesAVideoUpWithoutSkippingWhatWaitsAndUndoGoesBack() {
    launchWithQueue()
    openSpace()
    tapVideo("Comets")
    compose.awaitNode(hasText("Added to the end, 3 of 3"))
    tapVideo("Comets")
    compose.awaitNode(hasText("Already in the queue, 3 of 3"))
    snack("Play now")
    compose.awaitNode(hasText("Playing now. 1 video up next."))
    awaitQueue(a, c, b, current = c)
    plays(c)

    snack("Undo")
    awaitQueue(a, b, c, current = a)
    plays(a)
  }

  @Test
  fun aWholeFolderIsQueuedWhenThereIsAQueue() {
    launchWithQueue()
    compose.onNodeWithText("Play all").assertDoesNotExist()
    tapKey("Queue all")
    compose.awaitNode(hasText("All of these are already in the queue"))
    openSpace()
    tapKey("Queue all")
    compose.awaitNode(hasText("Added 2 videos"))
    awaitQueue(a, b, c, d, current = a)
    snack("Play now")
    awaitQueue(a, c, d, b, current = c)
  }

  @Test
  fun atTheEndTheQueueStaysAndATapPlaysAtOnce() {
    launchWithQueue()
    compose.onNodeWithContentDescription("Next video").performClick()
    plays(b)
    compose.playerReports(player, PlaybackState.Ended)
    compose.awaitSavedQueue(graph) { it?.ended == true }
    compose.onAllNodesWithContentDescription("Expand player").onFirst().performClick()
    compose.awaitNode(hasText("All 2 videos stay here until you clear them."))

    tapKey("Play from the start")
    compose.awaitNode(hasText("Playing from the start"))
    awaitQueue(a, b, current = a)
    plays(a)
    snack("Undo")
    compose.awaitSavedQueue(graph) { it?.ended == true && it.current == b }

    compose.dockPlayer()
    openSpace()
    tapVideo("Dust")
    compose.awaitNode(hasText("Queue kept. This plays now."))
    awaitQueue(a, b, d, current = d)
  }

  @Test
  fun clearTakesTwoTapsKeepsTheVideoPlayingAndCanBeUndone() {
    launchWithQueue()
    compose.onAllNodesWithContentDescription("Expand player").onFirst().performClick()
    compose.awaitNode(hasText("Clear"))
    tapKey("Clear")
    compose.awaitNode(hasText("Tap again to clear 2"))
    awaitQueue(a, b, current = a)
    tapKey("Tap again to clear 2")
    compose.awaitNode(hasText("Cleared 1 video"))
    compose.awaitSavedQueue(graph) { it == null }
    compose.onNode(isHeading("Arrays")).assertExists()

    snack("Undo")
    awaitQueue(a, b, current = a)
  }

  @Test
  fun withVideosSetToOpenInYouTubeATapStillAsksAndPlayHereInsteadFollowsTheQueue() {
    launchWithQueue()
    runBlocking { graph.settings.updateSettings { it.copy(openInYouTubeApp = true) } }
    openSpace()
    compose.waitForIdle()
    tapVideo("Comets")
    compose.awaitNode(isHeading("Open in YouTube"))
    awaitQueue(a, b, current = a)
    tapKey("Play here instead")
    compose.awaitNode(hasText("Added to the end, 3 of 3"))
    awaitQueue(a, b, c, current = a)

    tapKey("Queue all")
    compose.awaitNode(hasText("Added 1 video"))
    awaitQueue(a, b, c, d, current = a)
  }
}
