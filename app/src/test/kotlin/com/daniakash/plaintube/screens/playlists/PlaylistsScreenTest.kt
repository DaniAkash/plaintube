package com.daniakash.plaintube.screens.playlists

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Playlists
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.takeout.ImportDraft
import com.daniakash.plaintube.modules.takeout.LeftOut
import com.daniakash.plaintube.modules.takeout.TakeoutPlaylist
import com.daniakash.plaintube.modules.takeout.TakeoutSummary
import com.daniakash.plaintube.modules.takeout.applyImport
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.dockPlayer
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.playerPlays
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testPlayer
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
class PlaylistsScreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val plays = mutableListOf<PlayRequest>()
  private val cooking = listOf("c1ccccccccc", "c2ccccccccc", "c3ccccccccc")

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha")
    cooking.forEachIndexed { i, id -> graph.seedVideo(id, "Dish $i", "UCtest0", at = 100L + i, seconds = 600) }
    val summary =
      TakeoutSummary(
        files = emptyList(),
        creators = emptyList(),
        playlists = listOf(TakeoutPlaylist("PLcook", "Things to cook", false, cooking)),
        history = emptyList(),
        leftOut = LeftOut(),
        warnings = emptyList(),
      )
    runBlocking { graph.library.applyImport(ImportDraft(summary, emptySet()), now = 1) }
    compose.setContent { TestApp(graph, start = Playlists, player = player, onPlay = { plays += it }) }
    compose.awaitNode(isHeading("All playlists"))
  }

  private val player by lazy { testPlayer(compose.activity) }

  private fun watched(): List<String> = runBlocking { graph.library.history().observe().first().map { it.videoId } }

  private fun row(name: String) = compose.onNode(hasText(name) and hasText("Imported") and hasRole(Role.Button))

  @Test
  fun takeoutPlaylistsShowUpNextToWatchLater() {
    launch()
    compose.onNode(hasText("Watch later") and hasRole(Role.Button)).assertExists()
    row("Things to cook").assertExists()
    compose.onNode(hasText("3 videos, 30 min") and hasText("Things to cook")).assertExists()
  }

  @Test
  fun aPlaylistPlaysInOrderShufflesAndStartsAtARow() {
    launch()
    row("Things to cook").performScrollTo().performClick()
    compose.awaitNode(isHeading("Things to cook"))
    compose.onNodeWithText("3 videos, 30 min").assertExists()

    compose.onNode(hasText("Dish 1") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.dockPlayer()
    compose.playerPlays(player, cooking[1])
    compose.waitUntil(5_000) { watched() == listOf(cooking[1]) }
    compose.onNode(hasText("Queue all") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.onNode(hasText("Shuffle") and hasRole(Role.Button)).performScrollTo().performClick()

    assertEquals(cooking to 1, plays[0].videoIds to plays[0].startIndex)
    assertEquals(cooking to 0, plays[1].videoIds to plays[1].startIndex)
    assertEquals("Things to cook", plays[1].label)
    assertEquals(cooking.toSet(), plays[2].videoIds.toSet())
    assertEquals("Things to cook, shuffled", plays[2].label)
    compose.awaitNode(hasText("All of these are already in the queue"))
  }

  @Test
  fun anEmptyWatchLaterSaysSoInsteadOfPlaying() {
    launch()
    compose.onNode(hasText("Play") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("This playlist is empty"))
    assertEquals(emptyList<PlayRequest>(), plays)

    compose.onNode(hasText("Watch later") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.awaitNode(isHeading("Watch later"))
    compose.onNodeWithText("No videos yet").assertExists()
  }

  @Test
  fun coverCarouselBringsAPlaylistForwardPlaysItAndOpensIt() {
    launch()
    val cover = hasContentDescription("Things to cook") and hasClickAction()
    compose.onNode(cover).performClick()
    compose.waitUntil(5_000) {
      compose.onAllNodes(hasContentDescription("Next playlist") and isNotEnabled()).fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNode(hasText("Play") and hasRole(Role.Button)).performClick()
    compose.waitUntil(5_000) { plays.isNotEmpty() }
    assertEquals(cooking, plays.single().videoIds)
    compose.playerPlays(player, cooking.first())
    compose.waitUntil(5_000) { cooking.first() in watched() }
    compose.dockPlayer()

    compose.onNode(cover).performClick()
    compose.awaitNode(isHeading("Things to cook"))
    compose.onNode(hasContentDescription("Playlist cover, 3 videos")).assertExists()
  }
}
