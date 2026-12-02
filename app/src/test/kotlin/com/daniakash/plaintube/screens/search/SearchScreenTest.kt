package com.daniakash.plaintube.screens.search

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Search
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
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
class SearchScreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun seed() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val (curiosity) = graph.seedFolders("Curiosity", "Code")
    graph.file(curiosity, 0)
    graph.seedVideo("a1aaaaaaaaa", "Rockets and orbits", "UCtest0", at = 300, seconds = 100)
    graph.seedVideo("b1bbbbbbbbb", "Bread at home", "UCtest1", at = 200, seconds = 100)
    runBlocking {
      graph.library
        .videos()
        .upsert(
          listOf(
            VideoEntity("s1sssssssss", "Orbits in a minute", creatorId = "UCtest0", isShort = true, fetchedAt = 1),
          ),
        )
    }
  }

  private fun search(text: String) {
    val field = hasContentDescription("Search your library")
    compose.onNode(field).performTextClearance()
    compose.onNode(field).performTextInput(text)
  }

  @Test
  fun findsByTitleWordCreatorAndFolderName() {
    seed()
    compose.setContent { TestApp(graph, start = Search) }
    compose.awaitNode(hasContentDescription("Search your library"))

    search("orb")
    compose.awaitNode(hasText("Rockets and orbits") and hasRole(Role.Button))
    compose.onNode(hasText("Orbits in a minute")).assertDoesNotExist()

    search("alp")
    compose.awaitNode(hasText("Alpha") and hasText("Curiosity") and hasRole(Role.Button))

    search("cur")
    compose.awaitNode(hasText("Curiosity") and hasText("1 channel, 1 video") and hasRole(Role.Button))

    search("zzz")
    compose.awaitNode(hasText("No matches for “zzz”."))

    search("co")
    compose.awaitNode(hasText("Code") and hasRole(Role.Button))
    compose.onNode(hasText("Code") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("Code"))
  }

  @Test
  fun searchingTheLibraryLeavesOutShortsAndUnfollowedCreators() = runBlocking {
    seed()
    graph.library.creators().upsert(listOf(graph.library.creators().get("UCtest1")!!.copy(followed = false)))
    val results = graph.library.searchLibrary("  bet ")
    assertEquals("bet", results.query)
    assertEquals(emptyList<String>(), results.creators.map { it.name })
    assertEquals(listOf("a1aaaaaaaaa"), graph.library.searchLibrary("orbits").videos.map { it.video.id })
    assertEquals(SearchResults(), graph.library.searchLibrary("   "))
  }
}
