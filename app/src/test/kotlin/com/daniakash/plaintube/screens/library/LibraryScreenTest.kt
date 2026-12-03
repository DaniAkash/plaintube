package com.daniakash.plaintube.screens.library

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Library
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.WatchHistoryEntity
import com.daniakash.plaintube.modules.db.toggleWatchLater
import com.daniakash.plaintube.modules.feeds.ChannelFetch
import com.daniakash.plaintube.modules.feeds.ChannelVideoSource
import com.daniakash.plaintube.modules.feeds.FeedLimits
import com.daniakash.plaintube.modules.feeds.NoFeedRefresh
import com.daniakash.plaintube.modules.feeds.feedRefresher
import com.daniakash.plaintube.modules.feeds.updateFeedLimits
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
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

  @After fun close() = endApp(compose.activityRule.scenario, graph)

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
    compose.awaitNode(isHeading("Saved"))
  }

  private fun tile(title: String) = compose.onNode(hasText(title) and hasRole(Role.Button))

  @Test
  fun countsWhatWasSavedAndListsCreatorsWithTheirFolders() {
    launch()
    compose.onNode(hasText("Watch later") and hasText("1 video")).assertExists()
    compose.onNode(hasText("History") and hasText("2 videos")).assertExists()
    val list = compose.onNode(hasScrollToNodeAction())
    list.performScrollToNode(hasText("Sort") and hasRole(Role.Button))
    compose.onNode(isHeading("Unsorted")).assertExists()
    list.performScrollToNode(hasText("Alpha") and hasText("Curiosity") and hasRole(Role.Button))

    list.performScrollToNode(hasText("Watch later") and hasRole(Role.Button))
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
    compose.awaitNode(isHeading("Clear history?"))
    compose.onNode(hasText("Clear") and hasRole(Role.Button)).performClick()

    compose.awaitNode(hasText("No history yet"))
    runBlocking {
      assertEquals(0, graph.library.library().observeHistoryCount().first())
      assertEquals(listOf("a1aaaaaaaaa"), graph.library.playlists().videoIds("WL"))
    }
  }

  @Test
  fun addingAChannelFromItsLink() {
    val id = "UCabcdefghijklmnopqrstuv"
    graph =
      testGraph(folder.root)
        .copy(
          feeds = NoFeedRefresh.copy(checkOne = { ChannelFetch.Videos(emptyList(), channelName = "Kite Club") }),
        )
    graph.seedCreators("Alpha")
    compose.setContent { TestApp(graph, start = Library) }
    compose.awaitNode(hasText("Add channel") and hasRole(Role.Button))
    compose.onNode(hasText("Add channel") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("Add a channel"))

    compose.onNodeWithContentDescription("Channel link").performTextInput("https://www.youtube.com/@kiteclub")
    compose.onNode(hasText("Add") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("Handle links can't be added", substring = true))

    compose.onNodeWithContentDescription("Channel link").performTextClearance()
    compose.onNodeWithContentDescription("Channel link").performTextInput("https://m.youtube.com/channel/$id")
    compose.onNode(hasText("Add") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("Kite Club added to Unsorted"))
    compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Kite Club") and hasText("No folder"))
    assertEquals(true, runBlocking { graph.library.creators().get(id) }?.followed)
  }

  @Test
  fun aPauseStopsNewChannelsButNotShowingAHiddenOne() {
    val ids = listOf("UCabcdefghijklmnopqrstuv", "UChiddenhiddenhiddenhidd")
    val scope = CoroutineScope(Dispatchers.Main)
    var asked = 0
    val source = ChannelVideoSource { ChannelFetch.Videos(emptyList()).also { asked++ } }
    graph = testGraph(folder.root).let { it.copy(feeds = feedRefresher(scope, it.library, it.settings, source)) }
    runBlocking {
      graph.library.creators().upsert(listOf(CreatorEntity(ids[1], "Kite Club", "", "Sky", 1, "link", hidden = true)))
      graph.settings.updateFeedLimits { FeedLimits(coolDownUntil = Long.MAX_VALUE) }
    }
    compose.setContent { TestApp(graph, start = Library) }
    compose.awaitNode(hasText("Add channel") and hasRole(Role.Button))
    compose.onNode(hasText("Add channel") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("Add a channel"))

    compose.onNodeWithContentDescription("Channel link").performTextInput(ids[0])
    compose.onNode(hasText("Add") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("Checking is paused. Try again later."))

    compose.onNodeWithContentDescription("Channel link").performTextClearance()
    compose.onNodeWithContentDescription("Channel link").performTextInput(ids[1])
    compose.onNode(hasText("Add") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("Kite Club is back"))
    assertEquals(0, asked)
    scope.cancel()
  }
}
