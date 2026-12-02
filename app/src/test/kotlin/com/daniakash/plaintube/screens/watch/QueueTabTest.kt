package com.daniakash.plaintube.screens.watch

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Folders
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.PlaybackState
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
import com.daniakash.plaintube.testing.playerReports
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testPlayer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The saved queue of one channel's videos, opened on its tab from the bar above the tabs. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class QueueTabTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val player by lazy { testPlayer(compose.activity) }

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun id(n: Int) = "q%010d".format(n)

  /** Videos 1 to [count] in order, with video [current] the one that plays. */
  private fun launch(count: Int, current: Int, played: Set<Int> = emptySet()) {
    val empty = testGraph(folder.root)
    empty.seedCreators("Alpha")
    (1..count).forEach { empty.seedVideo(id(it), "Video $it", "UCtest0", at = it.toLong(), seconds = 60) }
    val queue = PlayQueue((1..count).map(::id), index = current - 1, played = played.mapTo(mutableSetOf(), ::id))
    runBlocking { empty.library.writeQueue(queue, null) }
    graph = empty.copy(queue = loadedQueue(empty.library))
    compose.setContent { TestApp(graph, start = Folders, player = player) }
    compose.awaitNode(hasContentDescription("Open queue"))
    compose.onNode(hasContentDescription("Open queue")).performClick()
    compose.awaitNode(isHeading("Up next, ${count - current}"))
    compose.onNode(hasContentDescription("Play")).performClick()
    compose.playerPlays(player, id(current))
    compose.waitForIdle()
  }

  private fun column() = compose.onNode(hasScrollToNodeAction() and hasAnyDescendant(hasContentDescription("Lists")))

  private fun row(n: Int) = compose.onNode(hasText("Video $n") and hasRole(Role.Button))

  private fun order(vararg numbers: Int) = numbers.map(::id)

  private fun awaitOrder(vararg numbers: Int) = compose.awaitSavedQueue(graph) { it?.ids == order(*numbers) }

  private fun at(node: SemanticsNodeInteraction, x: Float?): Offset {
    val list = column().fetchSemanticsNode().boundsInRoot
    val bounds = node.fetchSemanticsNode().boundsInRoot
    return Offset(x ?: (bounds.center.x - list.left), bounds.center.y - list.top)
  }

  private fun grip(n: Int): Offset {
    val inset = with(compose.density) { 30.dp.toPx() }
    return at(row(n), column().fetchSemanticsNode().boundsInRoot.width - inset)
  }

  /** Moves the finger that holds a row from [from] by [dy] pixels, as a hand does. */
  private fun moveBy(from: Offset, dy: Float) {
    (1..8).forEach { step -> column().performTouchInput { moveTo(from + Offset(0f, dy * step / 8)) } }
    compose.waitForIdle()
  }

  private fun lift() = column().performTouchInput { up() }

  private fun customAction(n: Int, label: String) {
    val action = row(n).fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
    compose.runOnIdle { action.action() }
  }

  @Test
  fun earlierVideosSayHowFarTheyGotAndTheOlderOnesAreFolded() {
    launch(count = 7, current = 5, played = setOf(3))
    compose.awaitNode(isHeading("Earlier, 4"))
    compose.awaitNode(hasText("Video 3") and hasText("Played"))
    compose.awaitNode(hasText("Video 4") and hasText("Skipped"))
    row(2).assertDoesNotExist()
    compose.onNodeWithText("Show 2 more").performClick()
    compose.awaitNode(hasText("Show fewer"))
    column().performScrollToNode(hasText("Video 1"))
    row(1).assertExists()
    compose.onNodeWithText("2 min").assertExists()
    compose.onNodeWithText("5 of 7").assertExists()
  }

  @Test
  fun theGripDragsAtOnceAndTheNewOrderIsSaved() {
    launch(count = 5, current = 1)
    val from = grip(2)
    column().performTouchInput { down(from) }
    moveBy(from, grip(4).y - from.y)
    compose.awaitNode(hasText("Video 2") and hasText("Move to 4 of 5"))
    lift()
    awaitOrder(1, 3, 4, 2, 5)
  }

  @Test
  fun aHeldRowCrossesThePlayingVideoAndUndoPutsItBack() {
    launch(count = 5, current = 2)
    val from = at(row(4), x = null)
    column().performTouchInput { down(from) }
    compose.mainClock.advanceTimeBy(1_000)
    moveBy(from, at(row(1), x = null).y - from.y)
    compose.awaitNode(hasText("Video 4") and hasText("Earlier, won't play"))
    lift()
    awaitOrder(4, 1, 2, 3, 5)
    compose.awaitNode(hasText("Moved to Earlier. It won't play."))
    compose.onNode(hasText("Undo") and hasRole(Role.Button)).performClick()
    awaitOrder(1, 2, 3, 4, 5)
  }

  @Test
  fun scrollingOverTheRowsMovesNothingAndATapStillJumps() {
    launch(count = 30, current = 1)
    column().performTouchInput {
      down(Offset(centerX, bottom * 0.8f))
      (1..8).forEach { moveBy(Offset(0f, -40f)) }
      up()
    }
    compose.waitForIdle()
    compose.awaitSavedQueue(graph) { it?.ids == (1..30).map(::id) }
    column().performScrollToNode(hasText("Video 9"))
    row(9).performClick()
    compose.awaitNode(hasText("Skipped 7 videos"))
    compose.playerPlays(player, id(9))
  }

  @Test
  fun aDragSurvivesTheNextVideoStarting() {
    launch(count = 5, current = 1)
    val from = grip(5)
    column().performTouchInput { down(from) }
    moveBy(from, grip(2).y - from.y)
    compose.awaitNode(hasText("Video 5") and hasText("Move to 2 of 5"))

    compose.playerReports(player, PlaybackState.Ended)
    compose.awaitNode(hasText("Video 5") and hasText("Move to 3 of 5"))
    lift()
    compose.awaitSavedQueue(graph) { it?.ids == order(1, 2, 5, 3, 4) && it.current == id(2) }
  }

  @Test
  fun aHeldVideoThatStartsPlayingIsLetGo() {
    launch(count = 4, current = 1)
    val from = grip(2)
    column().performTouchInput { down(from) }
    moveBy(from, 20f)
    compose.playerReports(player, PlaybackState.Ended)
    compose.awaitNode(isHeading("Earlier, 1"))
    moveBy(from, grip(4).y - from.y)
    lift()
    compose.awaitSavedQueue(graph) { it?.ids == order(1, 2, 3, 4) && it.current == id(2) }
  }

  @Test
  fun draggingToTheEdgeScrollsThroughALongQueue() {
    launch(count = 60, current = 1)
    val from = grip(2)
    column().performTouchInput { down(from) }
    val edge = column().fetchSemanticsNode().boundsInRoot.height - 10f
    column().performTouchInput { moveTo(Offset(from.x, edge)) }
    compose.awaitNode(hasText("Video 2") and hasText("Move to 60 of 60"), timeoutMillis = 20_000)
    lift()
    compose.awaitSavedQueue(graph) { it?.ids?.last() == id(2) && it.ids.size == 60 }
  }

  @Test
  fun screenReadersMoveAVideoUpAndDown() {
    launch(count = 4, current = 2)
    compose.awaitNode(hasText("Video 4") and hasStateDescription("4 of 4, Up next"))
    customAction(4, "Move up")
    awaitOrder(1, 2, 4, 3)
    customAction(4, "Move up")
    awaitOrder(1, 4, 2, 3)
    compose.awaitNode(hasText("Moved to Earlier. It won't play."))
    customAction(4, "Move down")
    awaitOrder(1, 2, 4, 3)
    compose.awaitNode(hasText("Plays again, 3 of 4"))
  }

  @Test
  fun oneTapSavesTheQueueAsAPlaylistThatCanBeRenamed() {
    launch(count = 3, current = 2)
    val save = hasText("Save as playlist") and hasRole(Role.Button)
    compose.onNode(save).performClick()
    compose.awaitNode(hasText("Saved as Alpha, ", substring = true))
    compose.onNode(save).performClick()
    compose.awaitNode(hasText("Already saved as Alpha, ", substring = true))
    compose.onNode(hasText("Rename") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("Rename playlist"))
    compose.onNode(hasContentDescription("Playlist name")).performTextReplacement("Road trip")
    compose.onNode(hasText("Save") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("Renamed to Road trip"))
    val saved = runBlocking {
      graph.library.playlists().all().associate { it.name to graph.library.playlists().videoIds(it.id) }
    }
    assertEquals(mapOf("Road trip" to order(1, 2, 3)), saved)

    customAction(3, "Move up")
    awaitOrder(1, 3, 2)
    compose.onNode(save).performClick()
    compose.awaitNode(hasText("Saved as Alpha, ", substring = true))
    awaitOrder(1, 3, 2)
  }
}
