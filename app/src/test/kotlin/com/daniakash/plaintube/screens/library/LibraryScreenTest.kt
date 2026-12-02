package com.daniakash.plaintube.screens.library

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Library
import com.daniakash.plaintube.modules.db.WatchHistoryEntity
import com.daniakash.plaintube.modules.db.toggleWatchLater
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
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
class LibraryScreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph

  @After fun close() = graph.library.close()

  private fun launch() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val (curiosity) = graph.seedFolders("Curiosity")
    graph.file(curiosity, 0)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    graph.seedVideo("b1bbbbbbbbb", "Bread", "UCtest1", at = 200, seconds = 100)
    runBlocking {
      graph.library
        .history()
        .record(listOf(WatchHistoryEntity("a1aaaaaaaaa", 10), WatchHistoryEntity("b1bbbbbbbbb", 20)))
      graph.library.toggleWatchLater("a1aaaaaaaaa")
    }
    compose.setContent { TestApp(graph, start = Library) }
    compose.awaitNode(isHeading("What you will not find here"))
  }

  private fun tile(title: String) = compose.onNode(hasText(title) and hasRole(Role.Button))

  @Test
  fun countsWhatWasSavedAndListsCreatorsWithTheirFolders() {
    launch()
    compose.onNodeWithText("Only 2 creators you chose, in the folders you made.").assertExists()
    compose.onNode(hasText("Watch later") and hasText("1 video")).assertExists()
    compose.onNode(hasText("History") and hasText("2 videos, kept on this phone")).assertExists()
    compose.onNode(isHeading("Unsorted")).assertExists()
    compose.onNode(hasText("Alpha") and hasText("Curiosity") and hasRole(Role.Button)).assertExists()
    compose.onNode(hasText("Sort them") and hasRole(Role.Button)).assertExists()

    tile("Watch later").performClick()
    compose.awaitNode(isHeading("Watch later"))
    compose.awaitNode(hasText("Rockets"))
  }

  @Test
  fun clearingHistoryKeepsPlaylists() {
    launch()
    tile("History").performClick()
    compose.awaitNode(hasText("Bread") and hasRole(Role.Button))
    compose.onNode(hasContentDescription("Clear history")).performClick()
    compose.awaitNode(isHeading("Clear your history?"))
    compose.onNode(hasText("Clear history") and hasRole(Role.Button)).performClick()

    compose.awaitNode(hasText("Nothing here"))
    runBlocking {
      assertEquals(0, graph.library.library().observeHistoryCount().first())
      assertEquals(listOf("a1aaaaaaaaa"), graph.library.playlists().videoIds("WL"))
    }
  }
}
