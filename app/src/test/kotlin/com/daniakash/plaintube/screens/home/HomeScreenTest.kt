package com.daniakash.plaintube.screens.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Home
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.feeds.FeedStatus
import com.daniakash.plaintube.modules.feeds.StopReason
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

// Paged lists take a few extra hops through Room's executors, which a busy build machine stretches.
private const val PAGED = 20_000L

// The paged feed runs on Compose's process-wide UI dispatcher, which Robolectric stops driving once an earlier test in
// the same sandbox set up its own screen; a different SDK level gives this class a sandbox of its own.
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = PHONE)
class HomeScreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val plays = mutableListOf<PlayRequest>()

  @After
  fun close() {
    if (::graph.isInitialized) graph.library.close()
  }

  private fun launch(): List<Long> {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    runBlocking {
      graph.library
        .creators()
        .upsert(listOf(CreatorEntity("UChistory", "Seen once", "", "Sky", 9, "history", followed = false)))
      graph.library
        .videos()
        .upsert(
          listOf(VideoEntity("s1sssssssss", "A quick one", 400, creatorId = "UCtest1", isShort = true, fetchedAt = 1)),
        )
    }
    graph.seedVideo("h1hhhhhhhhh", "From the history", "UChistory", at = 500, seconds = 60)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    graph.seedVideo("b1bbbbbbbbb", "Bread", "UCtest1", at = 200, seconds = 100)
    val folders = graph.seedFolders("Kitchen", "Empty")
    graph.file(folders[0], 1)
    compose.setContent { TestApp(graph, start = Home, onPlay = { plays += it }) }
    return folders
  }

  private val playButtons =
    SemanticsMatcher("plays a video") { node ->
      node.config
        .getOrElseNullable(SemanticsProperties.ContentDescription) { null }
        .orEmpty()
        .any { it.startsWith("Play ") }
    }

  private fun visiblePlays(): List<String> =
    compose
      .onAllNodes(playButtons)
      .fetchSemanticsNodes()
      .sortedBy { it.boundsInRoot.top }
      .map { it.config[SemanticsProperties.ContentDescription].single() }

  @Test
  fun followedCreatorsNewestFirstWithoutShortsOrHistoryOnlyVideos() {
    launch()
    compose.awaitNode(hasContentDescription("Play Rockets"), PAGED)

    assertEquals(listOf("Play Rockets", "Play Bread"), visiblePlays().take(2))
    compose.onNodeWithText("Alpha, ", substring = true).assertExists()

    compose.onNodeWithContentDescription("Play Rockets").performClick()
    assertEquals(listOf("a1aaaaaaaaa"), plays.single().videoIds)
    compose.waitUntil(PAGED) {
      runBlocking { graph.library.history().observe().first() }.map { it.videoId } == listOf("a1aaaaaaaaa")
    }
  }

  @Test
  fun folderChipsNarrowTheFeed() {
    launch()
    compose.awaitNode(hasText("Kitchen") and hasRole(Role.Tab))
    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { visiblePlays() == listOf("Play Bread") }

    compose.onNode(hasText("Empty") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasText("This folder has no creators. Add some from Folders."), PAGED)

    compose.onNode(hasText("All") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { visiblePlays().take(2) == listOf("Play Rockets", "Play Bread") }
  }

  @Test
  fun unsortedCreatorsGetANudgeAndYouTubeGetsCredit() {
    launch()
    compose.awaitNode(hasText("1 creator still unsorted. File them now?"))
    compose.awaitNode(hasContentDescription("Play Rockets"), PAGED)
    compose
      .onNode(hasScrollToKeyAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
      .performScrollToNode(hasContentDescription("developed with YouTube, opens YouTube"))
    compose.onNodeWithContentDescription("developed with YouTube, opens YouTube").assertHasClickAction()
    compose.onNodeWithText("That is everything from your creators. Nothing else gets added.").assertExists()
  }

  @Test
  fun refreshBannerSaysWhatIsHappening() {
    assertNull(refreshNote(FeedStatus()))
    assertEquals(
      "Checking for new videos. 120 of 1000 creators.",
      refreshNote(FeedStatus(running = true, checked = 120, total = 1000))?.text?.text,
    )
    assertEquals(
      "YouTube asked PlainTube to slow down. Checking is paused for a while.",
      refreshNote(FeedStatus(stopped = StopReason.Refused))?.text?.text,
    )
    assertEquals(
      "Couldn't reach YouTube. Pull down to try again.",
      refreshNote(FeedStatus(stopped = StopReason.Failing))?.text?.text,
    )
    assertEquals(
      "Waiting for a connection. Checking carries on when you are back online.",
      refreshNote(FeedStatus(running = true, waitingForNetwork = true))?.text?.text,
    )
  }
}
