package com.daniakash.plaintube.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.saveProgress
import com.daniakash.plaintube.modules.playback.writeQueue
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.awaitSavedQueue
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.loadedQueue
import com.daniakash.plaintube.testing.playerPlays
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testPlayer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The app as it starts again with a saved queue of three, stopped at the second. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class QueueRestartTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val player by lazy { testPlayer(compose.activity) }
  private val a = "a1aaaaaaaaa"
  private val b = "b1bbbbbbbbb"
  private val c = "c1ccccccccc"
  private val d = "d1ddddddddd"
  private val saved = PlayQueue(listOf(a, b, c), index = 1, played = setOf(a))

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun restart(queue: PlayQueue? = saved) {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha")
    listOf(a to "Arrays", b to "Bytes", c to "Comets", d to "Dust").forEachIndexed { i, (id, title) ->
      graph.seedVideo(id, title, "UCtest0", at = 400L - i, seconds = 100)
    }
    runBlocking {
      graph.library.writeQueue(queue, before = null)
      graph.library.saveProgress(b, 42, now = 1)
    }
    graph = graph.copy(queue = loadedQueue(graph.library))
    compose.setContent { TestApp(graph, start = Creator("UCtest0"), player = player) }
    compose.awaitNode(isHeading("Alpha"))
  }

  private fun tapButton(text: String) =
    compose.onNode(hasText(text) and hasRole(Role.Button)).performScrollTo().performClick()

  private fun awaitWatched(id: String) =
    compose.waitUntil(5_000) { runBlocking { graph.library.history().observe().first() }.firstOrNull()?.videoId == id }

  @Test
  fun theQueueIsBackInTheSlimBarAndYouTubeIsNotContactedUntilPlay() {
    restart()
    compose.onNodeWithText("Queue, 2 of 3").assertIsDisplayed()
    compose.onNodeWithText("Queue stopped here").assertExists()
    assertFalse("no player yet", player.isInitialized())

    compose.onNodeWithContentDescription("Open queue").performClick()
    compose.awaitNode(hasText("Queue") and hasRole(Role.Tab) and isSelected())
    compose.waitForIdle()
    assertFalse("looking at the queue starts nothing", player.isInitialized())

    compose.onNodeWithContentDescription("Dock the player").performClick()
    compose.awaitNode(hasText("Queue, 2 of 3"))
    assertFalse(player.isInitialized())

    compose.onNodeWithContentDescription("Play Bytes").performClick()
    compose.awaitNode(isHeading("Bytes"))
    compose.playerPlays(player, b)
    awaitWatched(b)
    compose.awaitSavedQueue(graph) { it == saved }
  }

  @Test
  fun thePlayButtonOnTheEmptyStageStartsTheVideoToo() {
    restart()
    compose.onNodeWithContentDescription("Open queue").performClick()
    compose.awaitNode(hasText("Play") and hasRole(Role.Button))
    compose.onNode(hasText("Play") and hasRole(Role.Button)).performClick()
    compose.playerPlays(player, b)
    awaitWatched(b)
    compose.onNode(hasText("Play") and hasRole(Role.Button)).assertDoesNotExist()
  }

  @Test
  fun aTapWhileClosedPlaysAtOnceRightAfterWhereTheQueueStopped() {
    restart()
    tapButton("Dust")
    compose.awaitNode(hasText("Queue kept. This plays now."))
    compose.awaitSavedQueue(graph) { it?.ids == listOf(a, b, d, c) && it.current == d }
    compose.playerPlays(player, d)
    awaitWatched(d)

    compose.onNode(hasText("Undo") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("Queue, 2 of 3"))
    compose.awaitSavedQueue(graph) { it == saved }
  }

  @Test
  fun closingThePlayerKeepsAQueueAndLetsASingleVideoGo() {
    restart()
    compose.onNodeWithContentDescription("Play Bytes").performClick()
    compose.playerPlays(player, b)
    awaitWatched(b)
    compose.onNodeWithContentDescription("Dock the player").performClick()
    compose.awaitNode(hasContentDescription("Close player"))
    compose.onNodeWithText("2 of 3, Alpha").assertExists()
    compose.onNodeWithContentDescription("Close player").performClick()
    compose.awaitNode(hasText("Player closed. Queue kept."))
    val snack = compose.onNodeWithText("Player closed. Queue kept.").fetchSemanticsNode().boundsInRoot
    val bar = compose.onNodeWithText("Queue, 2 of 3").fetchSemanticsNode().boundsInRoot
    assertTrue("the snackbar sits above the bar", snack.bottom <= bar.top)

    compose.onNode(hasText("Undo") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasContentDescription("Close player"))
    compose.awaitSavedQueue(graph) { it == saved }
  }

  @Test
  fun withoutAQueueThereIsNoBar() {
    restart(queue = null)
    compose.onNodeWithText("Queue,", substring = true).assertDoesNotExist()
    tapButton("Arrays")
    compose.playerPlays(player, a)
    awaitWatched(a)
    compose.onNodeWithContentDescription("Dock the player").performClick()
    compose.awaitNode(hasContentDescription("Close player"))
    compose.onNodeWithContentDescription("Close player").performClick()
    compose.awaitNode(hasText("Player closed"))
    compose.onNodeWithText("Queue,", substring = true).assertDoesNotExist()
    assertEquals(null, graph.queue.queue.value)
  }
}
