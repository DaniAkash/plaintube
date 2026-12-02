package com.daniakash.plaintube.screens.playlistedit

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Playlists
import com.daniakash.plaintube.modules.db.PlaylistEntity
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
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
class PlaylistEditTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val (code) = graph.seedFolders("Code")
    graph.file(code, 1)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 120)
    graph.seedVideo("a2aaaaaaaaa", "Bread", "UCtest0", at = 200, seconds = 60)
    graph.seedVideo("b1bbbbbbbbb", "Compilers", "UCtest1", at = 100, seconds = 180)
    compose.setContent { TestApp(graph, start = Playlists) }
    compose.awaitNode(hasText("New playlist") and hasRole(Role.Button))
    compose.onNode(hasText("New playlist") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasContentDescription("Playlist name"))
  }

  private fun only(): PlaylistEntity = runBlocking { graph.library.playlists().all().single() }

  private fun inPlaylist(): List<String> = runBlocking { graph.library.playlists().videoIds(only().id) }

  private fun scrollTo(matcher: SemanticsMatcher) {
    compose.awaitNode(matcher)
    compose.onNode(hasScrollToNodeAction()).performScrollToNode(matcher)
  }

  private fun add(title: String) {
    val search = hasContentDescription("Search your library")
    scrollTo(search)
    compose.onNode(search).performTextReplacement(title)
    val button = hasContentDescription("Add to playlist") and hasRole(Role.Switch)
    compose.waitUntil(5_000) { compose.onAllNodes(button).fetchSemanticsNodes().size == 1 }
    scrollTo(button)
    compose.onNode(button).performClick()
    // Until the row shows it was added, the next search would find this row's old button and take the video out again.
    compose.awaitNode(hasContentDescription("Remove from playlist") and hasRole(Role.Switch))
  }

  @Test
  fun stacksLibraryVideosWithoutDuplicatesAndReorders() {
    launch()
    assertEquals(listOf("Playlist 1"), listOf(only().name))
    compose.onNode(hasContentDescription("Playlist cover, no videos yet")).assertExists()
    add("Rockets")
    compose.waitUntil(5_000) { inPlaylist() == listOf("a1aaaaaaaaa") }
    add("Compilers")
    compose.waitUntil(5_000) { inPlaylist() == listOf("a1aaaaaaaaa", "b1bbbbbbbbb") }
    compose.awaitNode(hasContentDescription("Playlist cover, 2 videos"))

    scrollTo(hasContentDescription("Move down"))
    compose.onAllNodesWithContentDescription("Move down").onFirst().performClick()
    compose.waitUntil(5_000) { inPlaylist() == listOf("b1bbbbbbbbb", "a1aaaaaaaaa") }

    scrollTo(hasContentDescription("Remove from playlist") and hasRole(Role.Switch))
    compose.onAllNodes(hasContentDescription("Remove from playlist") and hasRole(Role.Switch)).onFirst().performClick()
    compose.waitUntil(5_000) { inPlaylist().size == 1 }
    compose.awaitNode(hasContentDescription("Playlist cover, 1 video"))
  }

  @Test
  fun namingSearchingAndFolderChipsNarrowTheLibrary() {
    launch()
    compose.onNode(hasContentDescription("Playlist name")).performTextClearance()
    compose.onNode(hasContentDescription("Playlist name")).performTextInput("Weekend")
    compose.waitUntil(5_000) { only().name == "Weekend" && only().named }

    scrollTo(hasContentDescription("Search your library"))
    compose.onNode(hasContentDescription("Search your library")).performTextInput("alpha")
    compose.waitUntil(5_000) { compose.onAllNodes(hasText("Compilers")).fetchSemanticsNodes().isEmpty() }
    compose.awaitNode(hasText("Bread"))

    compose.onNode(hasText("Code") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasText("No matches."))
  }
}
