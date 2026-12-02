package com.daniakash.plaintube.screens.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Home
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderVideoEntity
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.feeds.ChannelGroup
import com.daniakash.plaintube.modules.feeds.FeedRefresher
import com.daniakash.plaintube.modules.feeds.FeedStatus
import com.daniakash.plaintube.modules.feeds.NoFeedRefresh
import com.daniakash.plaintube.modules.feeds.StopReason
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.saveProgress
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.currentSettings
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
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import org.robolectric.annotation.Config

// Paged lists take a few extra hops through Room's executors, which a busy build machine stretches.
private const val PAGED = 20_000L

// The paged feed runs on Compose's process-wide UI dispatcher, which Robolectric stops driving once an earlier test in
// the same sandbox set up its own screen; a different SDK level gives this class a sandbox of its own, and the tests
// run in name order so the one that plays a video comes last.
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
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

  private fun launch(feeds: FeedRefresher = NoFeedRefresh): List<Long> {
    graph = testGraph(folder.root).copy(feeds = feeds)
    graph.seedCreators("Alpha", "Beta", "Cobalt")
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
    graph.seedVideo("c1ccccccccc", "Comet", "UCtest2", at = 250, seconds = 100)
    val folders = graph.seedFolders("Kitchen", "Empty", "Space")
    graph.file(folders[0], 1)
    graph.file(folders[2], 0)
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
  fun allShowsSortedChannelsNewestFirstWithoutShortsOrHistoryOnlyVideos() {
    launch()
    compose.awaitNode(hasContentDescription("Play Rockets"), PAGED)

    assertEquals(listOf("Play Rockets", "Play Bread"), visiblePlays())
    compose.onNodeWithText("Alpha, ", substring = true).assertExists()
  }

  // Playing a video leaves Robolectric's UI dispatcher unable to page the feed in later tests, so this one runs last.
  @Test
  fun zzPlayingAVideoMarksItWatched() {
    launch()
    compose.awaitNode(hasContentDescription("Play Rockets"), PAGED)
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
    compose.awaitNode(hasText("No channels in this folder. Add some from Folders."), PAGED)

    compose.onNode(hasText("All") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { visiblePlays() == listOf("Play Rockets", "Play Bread") }
  }

  @Test
  fun aVideoKeptInAFolderByAnUnsortedChannelStaysOutOfAll() {
    val folders = launch()
    runBlocking {
      graph.library.folders().pinVideo(FolderVideoEntity(folders[0], "c1ccccccccc"))
      graph.library.folders().pinVideo(FolderVideoEntity(folders[0], "h1hhhhhhhhh"))
    }
    compose.awaitNode(hasContentDescription("Play Rockets"), PAGED)
    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { visiblePlays() == listOf("Play From the history", "Play Comet", "Play Bread") }

    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { visiblePlays() == listOf("Play Comet") }

    compose.onNode(hasText("All") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { visiblePlays() == listOf("Play Rockets", "Play Bread") }
  }

  /** The titles on the Continue watching cards, left to right. */
  private fun continueCards(): List<String> =
    compose
      .onAllNodes(
        SemanticsMatcher("carries a video on") {
          it.config.getOrElseNullable(SemanticsActions.OnClick) { null }?.label?.startsWith("Play ") == true
        },
      )
      .fetchSemanticsNodes()
      .sortedBy { it.boundsInRoot.left }
      .map { it.config[SemanticsActions.OnClick].label!!.removePrefix("Play ") }

  @Test
  fun continueWatchingFollowsTheSelectedTab() {
    val folders = launch()
    runBlocking {
      graph.library.saveProgress("a1aaaaaaaaa", 30, now = 30)
      graph.library.saveProgress("b1bbbbbbbbb", 30, now = 20)
      graph.library.saveProgress("c1ccccccccc", 30, now = 10)
      graph.library.folders().pinVideo(FolderVideoEntity(folders[0], "c1ccccccccc"))
    }
    compose.waitUntil(PAGED) { continueCards() == listOf("Rockets", "Bread") }

    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { continueCards() == listOf("Bread", "Comet") }

    compose.onNode(hasText("Empty") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { continueCards().isEmpty() }
    compose.onNodeWithText("Continue watching").assertDoesNotExist()

    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { continueCards() == listOf("Comet") }

    runBlocking { graph.library.library().setHidden("UCtest0", true) }
    compose.onNode(hasText("All") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { continueCards() == listOf("Bread") }
  }

  @Test
  fun theChosenTabIsSavedAndHomeOpensOnItNextTime() {
    val folders = launch()
    compose.awaitNode(hasText("Kitchen") and hasRole(Role.Tab))
    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { graph.currentSettings().homeTab == "folder:${folders[0]}" }
  }

  @Test
  fun homeOpensOnTheSavedTab() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    graph.seedVideo("b1bbbbbbbbb", "Bread", "UCtest1", at = 200, seconds = 100)
    val folders = graph.seedFolders("Space", "Kitchen")
    graph.file(folders[0], 0)
    graph.file(folders[1], 1)
    runBlocking { graph.settings.updateSettings { it.copy(homeTab = "folder:${folders[1]}") } }
    compose.setContent { TestApp(graph, start = Home) }
    compose.awaitNode(hasText("Kitchen") and hasRole(Role.Tab) and isSelected())
    compose.waitUntil(PAGED) { visiblePlays() == listOf("Play Bread") }
  }

  private fun openOnSavedTab(key: (List<Long>) -> String) {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val folders = graph.seedFolders(*Array(15) { "Folder ${it + 1}" })
    graph.file(folders.last(), 0)
    runBlocking { graph.settings.updateSettings { it.copy(homeTab = key(folders)) } }
    compose.setContent { TestApp(graph, start = Home) }
  }

  private fun awaitWholeTab(name: String) {
    val tab = hasText(name) and hasRole(Role.Tab) and isSelected()
    compose.awaitNode(tab, PAGED)
    compose.waitForIdle()
    val shown = compose.onNode(tab).getBoundsInRoot()
    val row = compose.onNodeWithContentDescription("Filter by folder").getBoundsInRoot()
    assertTrue("$name is cut off: $shown in $row", shown.left >= row.left && shown.right <= row.right)
    assertTrue("$name has no width left", compose.onNode(tab).getUnclippedBoundsInRoot().right <= row.right)
  }

  @Test
  fun aSavedFolderTabFarAlongTheRowIsInViewOnLaunch() {
    openOnSavedTab { "folder:${it.last()}" }
    awaitWholeTab("Folder 15")
  }

  @Test
  fun aSavedUnsortedTabBehindManyFoldersIsInViewOnLaunch() {
    openOnSavedTab { "unsorted" }
    awaitWholeTab("Unsorted")
  }

  private val feedList =
    hasScrollToKeyAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

  private fun videoId(n: Int) = "v${n.toString().padStart(2, '0')}vvvvvvvv"

  /** Adds "Video 1" (oldest) to "Video [count]" (newest) by the channel at [creator]. */
  private fun seedVideos(count: Int, creator: Int = 0) =
    (1..count).forEach { graph.seedVideo(videoId(it), "Video $it", "UCtest$creator", at = it * 1_000L, seconds = 60) }

  @Test
  fun theTabsStayOnScreenFromEdgeToEdgeWhileTheFeedScrolls() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val folders = graph.seedFolders("Space", "Kitchen")
    graph.file(folders[0], 0)
    graph.file(folders[1], 1)
    seedVideos(12)
    graph.seedVideo("b1bbbbbbbbb", "Bread", "UCtest1", at = 200, seconds = 100)
    compose.setContent { TestApp(graph, start = Home) }
    compose.awaitNode(hasContentDescription("Play Video 12"), PAGED)
    val row = compose.onNodeWithContentDescription("Filter by folder")
    val before = row.getBoundsInRoot()
    compose.onNode(feedList).performScrollToKey(videoId(3))
    compose.waitForIdle()

    assertEquals(before, row.assertIsDisplayed().getBoundsInRoot())
    val screen = compose.onNode(isRoot()).getBoundsInRoot()
    assertEquals(screen.left to screen.right, before.left to before.right)
    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).assertIsDisplayed().performClick()
    compose.awaitNode(hasContentDescription("Play Bread"), PAGED)
  }

  @Test
  fun unsortedChannelsHaveTheirOwnTabAtTheEnd() {
    launch()
    compose.awaitNode(hasText("Unsorted") and hasRole(Role.Tab))
    val left = { name: String -> compose.onNode(hasText(name) and hasRole(Role.Tab)).getBoundsInRoot().left }
    assertTrue(left("Space") < left("Unsorted"))
    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { visiblePlays() == listOf("Play Comet") }
    compose.onNodeWithText("1 channel not in a folder").assertExists()
    compose.onNode(hasText("Sort") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("Where does Cobalt go?", substring = true), PAGED)
  }

  @Test
  fun theUnsortedTabGoesAwayOnceEveryChannelHasAFolder() {
    val folders = launch()
    compose.awaitNode(hasText("Unsorted") and hasRole(Role.Tab))
    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) { visiblePlays() == listOf("Play Comet") }
    graph.file(folders[0], 2)
    compose.waitUntil(PAGED) {
      compose.onAllNodes(hasText("Unsorted") and hasRole(Role.Tab)).fetchSemanticsNodes().isEmpty()
    }
    compose.waitUntil(PAGED) { visiblePlays().take(2) == listOf("Play Rockets", "Play Comet") }
  }

  @Test
  fun allExplainsItselfWhileNothingIsSorted() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha")
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    compose.setContent { TestApp(graph, start = Home) }
    compose.awaitNode(hasText("Nothing sorted yet"), PAGED)
    compose.onNode(hasText("Sort channels") and hasRole(Role.Button)).assertExists()
    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasContentDescription("Play Rockets"), PAGED)
  }

  @Test
  fun theFeedEndsWithoutYouTubeBranding() {
    launch()
    compose.awaitNode(hasContentDescription("Play Rockets"), PAGED)
    val branding = hasText("YouTube", substring = true) or hasContentDescription("YouTube", substring = true)
    compose.onNode(branding).assertDoesNotExist()
    compose.onNode(feedList).performScrollToNode(hasText("That's everything."))
    compose.onNode(branding).assertDoesNotExist()
  }

  @Test
  fun pullingDownChecksTheSelectedTab() {
    val pulled = mutableListOf<ChannelGroup>()
    val refreshNow = { group: ChannelGroup ->
      pulled += group
      null
    }
    val folders = launch(NoFeedRefresh.copy(refreshNow = refreshNow))
    fun pullOn(tab: String) {
      compose.awaitNode(hasText(tab) and hasRole(Role.Tab))
      compose.onNode(hasText(tab) and hasRole(Role.Tab)).performClick()
      compose.awaitNode(hasText(tab) and hasRole(Role.Tab) and isSelected())
      compose.onNode(feedList).performTouchInput { swipeDown() }
      compose.waitForIdle()
    }
    pullOn("Kitchen")
    pullOn("Unsorted")
    pullOn("All")
    assertEquals(listOf(ChannelGroup.InFolder(folders[0]), ChannelGroup.Unsorted, ChannelGroup.Sorted), pulled)
  }

  @Test
  fun statusLineSaysWhatIsHappening() {
    val now = 10L * 60 * 60 * 1000
    val minute = 60_000L
    assertEquals("Pull down to check for new videos", statusLine(FeedStatus(), now).text)
    assertEquals("Updated just now", statusLine(FeedStatus(updatedAt = now - 20_000), now).text)
    assertEquals("Updated 5 min ago", statusLine(FeedStatus(updatedAt = now - 5 * minute), now).text)
    assertEquals("Updated 3 h ago", statusLine(FeedStatus(updatedAt = now - 200 * minute), now).text)
    val running = statusLine(FeedStatus(running = true, checked = 250, total = 1000), now)
    assertEquals("Checking for new videos \u00b7 250 of 1000", running.text)
    assertEquals(0.25f, running.progress)
    assertEquals(
      "Waiting for a connection \u00b7 250 of 1000",
      statusLine(FeedStatus(running = true, checked = 250, total = 1000, waitingForNetwork = true), now).text,
    )
    val paused = statusLine(FeedStatus(stopped = StopReason.Refused, updatedAt = now), now)
    assertEquals("Paused at YouTube's request", paused.text)
    assertEquals(true, paused.error)
    assertEquals(
      "Couldn't reach YouTube. Pull down to try again.",
      statusLine(FeedStatus(stopped = StopReason.Failing), now).text,
    )
  }

  @Test
  fun refreshStatusNeverMovesTheFeed() {
    val status = mutableStateOf(FeedStatus(updatedAt = 1))
    graph = testGraph(folder.root).copy(feeds = NoFeedRefresh.copy(status = status))
    graph.seedCreators("Alpha")
    graph.file(graph.seedFolders("Space").single(), 0)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    compose.setContent { TestApp(graph, start = Home) }
    compose.awaitNode(hasContentDescription("Play Rockets"), PAGED)
    fun top() = compose.onNodeWithContentDescription("Play Rockets").fetchSemanticsNode().boundsInRoot.top
    val idle = top()

    listOf(
        FeedStatus(running = true, checked = 0, total = 1000),
        FeedStatus(running = true, checked = 640, total = 1000, waitingForNetwork = true),
        FeedStatus(stopped = StopReason.Refused),
        FeedStatus(stopped = StopReason.Failing),
        FeedStatus(updatedAt = 2),
      )
      .forEach {
        status.value = it
        compose.waitForIdle()
        assertEquals("for $it", idle, top())
      }
    compose.onNodeWithText("Updated", substring = true).assertExists()
  }

  @Test
  fun comingBackToHomeShowsTheFeedWithoutLoadingAgain() {
    launch()
    compose.awaitNode(hasContentDescription("Play Rockets"), PAGED)
    compose.onNode(hasText("Folders") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(PAGED) {
      compose.onAllNodes(hasContentDescription("Play Rockets")).fetchSemanticsNodes().isEmpty()
    }

    compose.onNode(hasText("Home") and hasRole(Role.Tab)).performClick()
    compose.waitForIdle()
    compose.onNodeWithContentDescription("Play Rockets").assertExists()
  }

  @Test
  fun newVideosWhileScrolledShowAPillAndLeaveTheReaderWhereTheyWere() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha")
    graph.file(graph.seedFolders("Space").single(), 0)
    seedVideos(12)
    compose.setContent { TestApp(graph, start = Home) }
    compose.awaitNode(hasContentDescription("Play Video 12"), PAGED)
    compose.onNode(feedList).performScrollToKey(videoId(6))
    compose.waitForIdle()
    fun top() = compose.onNodeWithContentDescription("Play Video 6").fetchSemanticsNode().boundsInRoot.top
    val before = top()

    graph.seedVideo("v13vvvvvvvv", "Video 13", "UCtest0", at = 13_000L, seconds = 60)
    compose.awaitNode(hasText("1 new video \u2191"), PAGED)
    assertEquals(before, top())

    compose.onNodeWithText("1 new video \u2191").performClick()
    compose.awaitNode(hasContentDescription("Play Video 13"), PAGED)
    compose.waitUntil(PAGED) { compose.onAllNodes(hasText("1 new video \u2191")).fetchSemanticsNodes().isEmpty() }
  }
}
