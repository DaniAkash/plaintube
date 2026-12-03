package com.daniakash.plaintube.components.video

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.app.FolderDetail
import com.daniakash.plaintube.app.History
import com.daniakash.plaintube.app.Home
import com.daniakash.plaintube.app.PlaylistDetail
import com.daniakash.plaintube.app.Route
import com.daniakash.plaintube.app.Search
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.recordWatch
import com.daniakash.plaintube.modules.playback.saveProgress
import com.daniakash.plaintube.modules.playback.writeQueue
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.awaitSavedQueue
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.loadedQueue
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testPlayer
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** With a queue of two, every place that shows a video puts it in the queue and takes it out again from its menu. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class VideoMenuPlacesTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val player by lazy { testPlayer(compose.activity) }
  private val a = "a1aaaaaaaaa"
  private val b = "b1bbbbbbbbb"
  private val c = "c1ccccccccc"

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch(seed: suspend AppGraph.() -> Unit = {}, start: (Long) -> Route) {
    val empty = testGraph(folder.root)
    empty.seedCreators("Alpha", "Beta")
    val (space) = empty.seedFolders("Space")
    empty.file(space, 1)
    empty.seedVideo(a, "Arrays", "UCtest0", at = 300, seconds = 100)
    empty.seedVideo(b, "Bytes", "UCtest0", at = 200, seconds = 100)
    empty.seedVideo(c, "Comets", "UCtest1", at = 100, seconds = 100)
    runBlocking {
      empty.library.writeQueue(PlayQueue(listOf(a, b)), null)
      empty.seed()
    }
    graph = empty.copy(queue = loadedQueue(empty.library))
    compose.setContent { TestApp(graph, start = start(space), player = player) }
  }

  private fun openMenu(title: String) {
    compose.awaitNode(hasText(title))
    val at = compose.onAllNodes(hasText(title), useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot
    val buttons = compose.onAllNodesWithContentDescription("More options")
    val nearest =
      buttons.fetchSemanticsNodes().withIndex().minBy { (_, node) ->
        abs(node.boundsInRoot.center.y - at.center.y) + abs(node.boundsInRoot.left - at.right) / 10
      }
    buttons[nearest.index].performClick()
    compose.awaitNode(hasText(title) and isHeading(title))
  }

  private fun choose(text: String) = compose.onNode(hasText(text) and hasRole(Role.Button)).performClick()

  private fun queuesAndUnqueues() {
    openMenu("Comets")
    compose.onNode(hasText("Remove from queue")).assertDoesNotExist()
    choose("Play last")
    compose.awaitNode(hasText("Plays last, 3 of 3"))
    compose.awaitSavedQueue(graph) { it?.ids == listOf(a, b, c) }
    compose.waitForIdle()
    openMenu("Comets")
    choose("Play next")
    compose.awaitNode(hasText("Plays next, 2 of 3"))
    compose.awaitSavedQueue(graph) { it?.ids == listOf(a, c, b) }
    compose.waitForIdle()
    openMenu("Comets")
    choose("Remove from queue")
    compose.awaitNode(hasText("Removed from the queue"))
    compose.awaitSavedQueue(graph) { it?.ids == listOf(a, b) }
  }

  @Test
  fun fromHome() {
    launch { Home }
    queuesAndUnqueues()
  }

  @Test
  fun fromContinueWatching() {
    // Too old for the feed below, so its only card is the one to carry on with.
    launch(
      seed = {
        library.videos().get(c)?.let { library.videos().upsert(listOf(it.copy(publishedAt = null))) }
        library.saveProgress(c, 50, now = 1)
      },
    ) {
      Home
    }
    compose.awaitNode(hasText("Continue watching"))
    queuesAndUnqueues()
  }

  @Test
  fun fromSearch() {
    launch { Search }
    compose.awaitNode(hasContentDescription("Search your library"))
    compose.onNode(hasContentDescription("Search your library")).performTextInput("com")
    queuesAndUnqueues()
  }

  @Test
  fun fromAFolder() {
    launch { FolderDetail(it) }
    queuesAndUnqueues()
  }

  @Test
  fun fromAChannel() {
    launch { Creator("UCtest1") }
    queuesAndUnqueues()
  }

  @Test
  fun fromAPlaylist() {
    var id = ""
    launch(seed = { id = library.createPlaylist("Mix", now = 1, videoIds = listOf(c)) }) { PlaylistDetail(id) }
    queuesAndUnqueues()
  }

  @Test
  fun fromTheHistory() {
    launch(seed = { library.recordWatch(c, now = 1) }) { History }
    queuesAndUnqueues()
  }

  @Test
  fun fromTheListsUnderThePlayer() {
    launch { Creator("UCtest1") }
    compose.awaitNode(hasContentDescription("Open queue"))
    compose.onNode(hasContentDescription("Open queue")).performClick()
    compose.awaitNode(hasText("Alpha") and hasRole(Role.Tab))
    compose.onNode(hasText("Alpha") and hasRole(Role.Tab)).performClick()
    val list = hasScrollToNodeAction() and hasAnyDescendant(hasContentDescription("Lists"))
    compose.awaitNode(hasContentDescription("Remove from queue: Bytes"))
    compose.onNode(list).performScrollToNode(hasContentDescription("Remove from queue: Bytes"))
    openMenu("Bytes")
    compose.onNode(hasText("Play last") and hasRole(Role.Button)).assertExists()
    choose("Remove from queue")
    compose.awaitSavedQueue(graph) { it == null }
  }

  @Test
  fun theVideoThatPlaysHasNothingToQueue() {
    launch { Creator("UCtest0") }
    openMenu("Arrays")
    compose.onNode(hasText("Play next")).assertDoesNotExist()
    compose.onNode(hasText("Play last")).assertDoesNotExist()
    compose.onNode(hasText("Remove from queue")).assertDoesNotExist()
    compose.onNode(hasText("Watch later") and hasRole(Role.Button)).assertExists()
  }
}
