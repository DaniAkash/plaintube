package com.daniakash.plaintube.screens.home

import androidx.activity.ComponentActivity
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Home
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderVideoEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.feeds.ChannelGroup
import com.daniakash.plaintube.modules.feeds.FeedRefresher
import com.daniakash.plaintube.modules.feeds.FeedStatus
import com.daniakash.plaintube.modules.feeds.NoFeedRefresh
import com.daniakash.plaintube.modules.feeds.StopReason
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.playback.PlaybackState
import com.daniakash.plaintube.modules.playback.saveProgress
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.currentSettings
import com.daniakash.plaintube.testing.dockPlayer
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.playerReports
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testPlayer
import java.util.Collections
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

// The feed takes a few hops through Room's executors, which a busy build machine stretches.
private const val FEED = 20_000L

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class HomeScreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val plays = mutableListOf<PlayRequest>()

  @After
  fun close() {
    if (::graph.isInitialized) endApp(compose.activityRule.scenario, graph)
  }

  private val player by lazy { testPlayer(compose.activity) }

  private fun watched(): List<String> = runBlocking { graph.library.history().observe().first().map { it.videoId } }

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
    compose.setContent { TestApp(graph, start = Home, player = player, onPlay = { plays += it }) }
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
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)

    assertEquals(listOf("Play Rockets", "Play Bread"), visiblePlays())
    compose.onNodeWithText("Alpha, ", substring = true).assertExists()
  }

  @Test
  fun aVideoIsWatchedOnceItPlaysAndNotWhenItIsOnlyOpened() {
    launch()
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
    compose.onNodeWithContentDescription("Play Rockets").performClick()
    assertEquals(listOf("a1aaaaaaaaa"), plays.single().videoIds)
    compose.waitUntil(FEED) { player.isInitialized() && player.value.status.videoId == "a1aaaaaaaaa" }
    compose.playerReports(player, PlaybackState.Buffering)
    compose.waitForIdle()
    assertEquals(emptyList<String>(), watched())

    compose.playerReports(player, PlaybackState.Playing)
    compose.waitUntil(FEED) { watched() == listOf("a1aaaaaaaaa") }
  }

  @Test
  fun closingAVideoBeforeItPlaysLeavesNoTrace() {
    launch()
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
    compose.onNodeWithContentDescription("Play Rockets").performClick()
    compose.dockPlayer()
    compose.onNodeWithContentDescription("Close player").performClick()
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
    compose.waitForIdle()

    assertEquals(emptyList<String>(), watched())
    compose.onNodeWithText("Watched").assertDoesNotExist()
  }

  @Test
  fun folderChipsNarrowTheFeed() {
    launch()
    compose.awaitNode(hasText("Kitchen") and hasRole(Role.Tab))
    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { visiblePlays() == listOf("Play Bread") }

    compose.onNode(hasText("Empty") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasText("No channels in this folder. Add some from Folders."), FEED)

    compose.onNode(hasText("All") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { visiblePlays() == listOf("Play Rockets", "Play Bread") }
  }

  @Test
  fun aVideoKeptInAFolderByAnUnsortedChannelStaysOutOfAll() {
    val folders = launch()
    runBlocking {
      graph.library.folders().pinVideo(FolderVideoEntity(folders[0], "c1ccccccccc"))
      graph.library.folders().pinVideo(FolderVideoEntity(folders[0], "h1hhhhhhhhh"))
    }
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { visiblePlays() == listOf("Play From the history", "Play Comet", "Play Bread") }

    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { visiblePlays() == listOf("Play Comet") }

    compose.onNode(hasText("All") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { visiblePlays() == listOf("Play Rockets", "Play Bread") }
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
    compose.waitUntil(FEED) { continueCards() == listOf("Rockets", "Bread") }

    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { continueCards() == listOf("Bread", "Comet") }

    compose.onNode(hasText("Empty") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { continueCards().isEmpty() }
    compose.onNodeWithText("Continue watching").assertDoesNotExist()

    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { continueCards() == listOf("Comet") }

    runBlocking { graph.library.library().setHidden("UCtest0", true) }
    compose.onNode(hasText("All") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { continueCards() == listOf("Bread") }
  }

  @Test
  fun theChosenTabIsSavedAndHomeOpensOnItNextTime() {
    val folders = launch()
    compose.awaitNode(hasText("Kitchen") and hasRole(Role.Tab))
    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { graph.currentSettings().homeTab == "folder:${folders[0]}" }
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
    compose.waitUntil(FEED) { visiblePlays() == listOf("Play Bread") }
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
    compose.awaitNode(tab, FEED)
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

  private fun videoId(n: Int) = "v${n.toString().padStart(3, '0')}vvvvvvv"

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
    compose.awaitNode(hasContentDescription("Play Video 12"), FEED)
    val row = compose.onNodeWithContentDescription("Filter by folder")
    val before = row.getBoundsInRoot()
    compose.onNode(feedList).performScrollToKey(videoId(3))
    compose.waitForIdle()

    assertEquals(before, row.assertIsDisplayed().getBoundsInRoot())
    val screen = compose.onNode(isRoot()).getBoundsInRoot()
    assertEquals(screen.left to screen.right, before.left to before.right)
    compose.onNode(hasText("Kitchen") and hasRole(Role.Tab)).assertIsDisplayed().performClick()
    compose.awaitNode(hasContentDescription("Play Bread"), FEED)
  }

  /** Space holds "Video 1" to "Video [count]", Kitchen "Dish 1" to "Dish 80", and Home is open on All. */
  private fun launchTwoTabs(count: Int) {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val folders = graph.seedFolders("Space", "Kitchen")
    graph.file(folders[0], 0)
    graph.file(folders[1], 1)
    seedVideos(count)
    (1..80).forEach { graph.seedVideo(dishId(it), "Dish $it", "UCtest1", at = -it * 1_000L, seconds = 60) }
    compose.setContent { TestApp(graph, start = Home) }
    compose.awaitNode(hasContentDescription("Play Video $count"), FEED)
  }

  private fun dishId(n: Int) = "d${n.toString().padStart(3, '0')}ddddddd"

  private fun choose(tab: String) {
    compose.onNode(hasText(tab) and hasRole(Role.Tab)).performClick()
    compose.waitForIdle()
  }

  /** Reads down the feed a few videos at a time, as far as [last], and stops part of the way into it. */
  private fun readDownTo(last: String, through: List<String>) {
    (through.filterIndexed { i, _ -> i % 10 == 9 } + last).forEach { key ->
      compose.waitUntil(FEED) {
        compose.onNode(feedList).fetchSemanticsNode().config[SemanticsProperties.IndexForKey](key) >= 0
      }
      compose.onNode(feedList).performScrollToKey(key)
      compose.waitForIdle()
    }
    compose.onNode(feedList).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 40f) }
    compose.waitForIdle()
  }

  private fun topOf(title: String) =
    compose.onNodeWithContentDescription("Play $title").fetchSemanticsNode().let { it.positionInRoot.y }

  @Test
  fun eachTabKeepsItsPlaceFarDownTheFeedAcrossTabsAndScreens() {
    launchTwoTabs(count = 150)
    readDownTo(videoId(40), through = (150 downTo 41).map(::videoId))
    val inAll = topOf("Video 40")

    choose("Kitchen")
    compose.awaitNode(hasContentDescription("Play Dish 1"), FEED)
    readDownTo(dishId(70), through = (1..69).map(::dishId))
    val inKitchen = topOf("Dish 70")

    choose("All")
    compose.awaitNode(hasContentDescription("Play Video 40"), FEED)
    assertEquals(inAll, topOf("Video 40"))

    choose("Kitchen")
    compose.awaitNode(hasContentDescription("Play Dish 70"), FEED)
    assertEquals(inKitchen, topOf("Dish 70"))

    choose("Folders")
    compose.waitUntil(FEED) {
      compose.onAllNodes(hasContentDescription("Play Dish 70")).fetchSemanticsNodes().isEmpty()
    }
    choose("Home")
    compose.awaitNode(hasContentDescription("Play Dish 70"), FEED)
    assertEquals(inKitchen, topOf("Dish 70"))
    choose("All")
    compose.awaitNode(hasContentDescription("Play Video 40"), FEED)
    assertEquals(inAll, topOf("Video 40"))
  }

  @Test
  fun manyUploadsWhileATabIsHiddenLeaveItOnTheSameVideo() {
    launchTwoTabs(count = 90)
    readDownTo(videoId(40), through = (90 downTo 41).map(::videoId))
    val before = topOf("Video 40")
    choose("Kitchen")
    compose.awaitNode(hasContentDescription("Play Dish 1"), FEED)
    (1..260).forEach {
      graph.seedVideo("n${it.toString().padStart(3, '0')}nnnnnnn", "New $it", "UCtest0", 900_000L + it, seconds = 60)
    }

    choose("All")
    compose.awaitNode(hasText("260 new videos \u2191"), FEED)
    assertEquals(before, topOf("Video 40"))
    compose.onNodeWithText("260 new videos \u2191").performClick()
    compose.awaitNode(hasContentDescription("Play New 260"), FEED)
  }

  @Test
  fun aTabLeftAtItsTopShowsNewUploadsThere() {
    launchTwoTabs(count = 12)
    choose("Kitchen")
    compose.awaitNode(hasContentDescription("Play Dish 1"), FEED)
    graph.seedVideo("n1nnnnnnnnn", "Brand new", "UCtest0", at = 900_000L, seconds = 60)
    choose("All")
    compose.awaitNode(hasContentDescription("Play Brand new"), FEED)
    compose.onNodeWithText("Newest first").assertIsDisplayed()
    compose.onNodeWithText("1 new video \u2191").assertDoesNotExist()
  }

  @Test
  fun aVideoUnderTheHeadingStaysPutWhenANewOneArrives() {
    launchTwoTabs(count = 12)
    compose.onNode(feedList).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 30f) }
    compose.waitForIdle()
    compose.onNodeWithText("Newest first").assertExists()
    val before = topOf("Video 12")
    graph.seedVideo("n1nnnnnnnnn", "Brand new", "UCtest0", at = 900_000L, seconds = 60)
    compose.awaitNode(hasText("1 new video \u2191"), FEED)
    assertEquals(before, topOf("Video 12"))
  }

  @Test
  fun readingGoesOnAtTheNextVideoWhenTheOneReadIsGone() {
    fun cards(vararg ids: String) = ids.map { FeedCard(it, it, 1, null, null, null, null, false, null) }
    val before = cards("a", "b", "c", "d")
    assertEquals(3, placeIn(FeedCards(cards("x", "y", "a", "b", "c"), complete = false), before, "b"))
    assertEquals(1, placeIn(FeedCards(cards("a", "c", "d"), complete = false), before, "b"))
    assertEquals(null, placeIn(FeedCards(cards("x", "y", "a"), complete = false), before, "b"))
    assertEquals(2, placeIn(FeedCards(cards("x", "y", "a"), complete = true), before, "b"))
    assertEquals(null, placeIn(FeedCards(emptyList(), complete = true), before, "b"))
  }

  @Test
  fun choosingTheSelectedTabGoesToItsTop() {
    launchTwoTabs(count = 90)
    readDownTo(videoId(40), through = (90 downTo 41).map(::videoId))
    choose("All")
    compose.awaitNode(hasContentDescription("Play Video 90"), FEED)
    compose.onNodeWithText("Newest first").assertIsDisplayed()
  }

  @Test
  fun aWriteReadsOnlyTheTabOnScreenAgain() {
    val reads = Collections.synchronizedList(mutableListOf<String>())
    val library =
      Room.inMemoryDatabaseBuilder(
          ApplicationProvider.getApplicationContext(),
          PlainTubeDatabase::class.java,
        )
        .allowMainThreadQueries()
        .setQueryCallback({ sql, _ -> if ("ORDER BY video.publishedAt DESC" in sql) reads += sql }, { it.run() })
        .build()
    graph = testGraph(folder.root).also { it.library.close() }.copy(library = library)
    graph.seedCreators("Alpha", "Beta", "Cobalt")
    graph.seedFolders("Space", "Kitchen", "Empty").take(2).forEachIndexed { i, id -> graph.file(id, i) }
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    compose.setContent { TestApp(graph, start = Home) }
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
    listOf("Space", "Kitchen", "Empty", "Unsorted", "All").forEach(::choose)
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
    compose.waitForIdle()

    reads.clear()
    graph.seedVideo("a2aaaaaaaaa", "Orbits", "UCtest0", at = 400, seconds = 100)
    compose.awaitNode(hasContentDescription("Play Orbits"), FEED)
    compose.waitForIdle()
    assertEquals(reads.joinToString("\n"), 1, reads.size)
  }

  @Test
  fun unsortedChannelsHaveTheirOwnTabAtTheEnd() {
    launch()
    compose.awaitNode(hasText("Unsorted") and hasRole(Role.Tab))
    val left = { name: String -> compose.onNode(hasText(name) and hasRole(Role.Tab)).getBoundsInRoot().left }
    assertTrue(left("Space") < left("Unsorted"))
    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { visiblePlays() == listOf("Play Comet") }
    compose.onNodeWithText("1 channel not in a folder").assertExists()
    compose.onNode(hasText("Sort") and hasRole(Role.Button)).performClick()
    compose.awaitNode(hasText("Where does Cobalt go?", substring = true), FEED)
  }

  @Test
  fun theUnsortedTabGoesAwayOnceEveryChannelHasAFolder() {
    val folders = launch()
    compose.awaitNode(hasText("Unsorted") and hasRole(Role.Tab))
    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) { visiblePlays() == listOf("Play Comet") }
    graph.file(folders[0], 2)
    compose.waitUntil(FEED) {
      compose.onAllNodes(hasText("Unsorted") and hasRole(Role.Tab)).fetchSemanticsNodes().isEmpty()
    }
    compose.waitUntil(FEED) { visiblePlays().take(2) == listOf("Play Rockets", "Play Comet") }
  }

  @Test
  fun allExplainsItselfWhileNothingIsSorted() {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha")
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    compose.setContent { TestApp(graph, start = Home) }
    compose.awaitNode(hasText("Nothing sorted yet"), FEED)
    compose.onNode(hasText("Sort channels") and hasRole(Role.Button)).assertExists()
    compose.onNode(hasText("Unsorted") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
  }

  @Test
  fun theFeedEndsWithoutYouTubeBranding() {
    launch()
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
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

  /** Home on a feed of 12 videos, with a refresh status the test sets. The clock only moves when told to. */
  private fun launchWithStatus(status: MutableState<FeedStatus>, refreshNow: () -> Unit = {}) {
    graph =
      testGraph(folder.root)
        .copy(
          feeds =
            NoFeedRefresh.copy(
              status = status,
              refreshNow = {
                refreshNow()
                null
              },
            ),
        )
    graph.seedCreators("Alpha")
    graph.file(graph.seedFolders("Space").single(), 0)
    seedVideos(12)
    compose.setContent { TestApp(graph, start = Home) }
    compose.awaitNode(hasContentDescription("Play Video 12"), FEED)
    compose.waitForIdle()
    compose.mainClock.autoAdvance = false
    pass(2_000)
  }

  private fun pass(millis: Long) {
    compose.waitForIdle()
    compose.mainClock.advanceTimeBy(millis)
    compose.waitForIdle()
  }

  @Test
  fun refreshStatusNeverMovesTheFeed() {
    val status = mutableStateOf(FeedStatus(updatedAt = 1))
    launchWithStatus(status)
    fun checkNothingMoves(video: String) {
      val idle = topOf(video)
      listOf(
          FeedStatus(running = true, checked = 0, total = 1000),
          FeedStatus(running = true, checked = 640, total = 1000, waitingForNetwork = true),
          FeedStatus(stopped = StopReason.Refused),
          FeedStatus(stopped = StopReason.Failing),
          FeedStatus(updatedAt = 2),
        )
        .forEach {
          status.value = it
          listOf(50L, 100L, 500L, 3_500L).forEach { millis ->
            pass(millis)
            assertEquals("for $it", idle, topOf(video))
          }
        }
    }
    checkNothingMoves("Video 12")
    compose.onNode(feedList).performScrollToKey(videoId(6))
    pass(2_000)
    checkNothingMoves("Video 6")
  }

  @Test
  fun statusTextHidesByItselfUnlessItExplainsWhyNothingIsNew() {
    val status = mutableStateOf(FeedStatus(updatedAt = 1))
    launchWithStatus(status)
    pass(500)
    compose.onNodeWithText("Updated", substring = true).assertDoesNotExist()

    status.value = FeedStatus(running = true, checked = 1, total = 10, updatedAt = 1)
    pass(1_000)
    compose.onNodeWithText("Checking for new videos \u00b7 1 of 10").assertIsDisplayed()
    status.value = status.value.copy(checked = 2)
    pass(2_500)
    compose.onNodeWithText("Checking", substring = true).assertDoesNotExist()
    compose.onNodeWithContentDescription("Checking for new videos").assertIsDisplayed()

    status.value = status.value.copy(waitingForNetwork = true)
    pass(20_000)
    compose.onNodeWithText("Waiting for a connection \u00b7 2 of 10").assertIsDisplayed()

    status.value = FeedStatus(updatedAt = System.currentTimeMillis())
    pass(1_000)
    compose.onNodeWithText("Updated just now").assertIsDisplayed()
    compose.onNodeWithContentDescription("Checking for new videos").assertDoesNotExist()
    pass(2_500)
    compose.onNodeWithText("Updated", substring = true).assertDoesNotExist()

    status.value = FeedStatus(stopped = StopReason.Failing)
    pass(20_000)
    compose.onNodeWithText("Couldn't reach YouTube. Pull down to try again.").assertIsDisplayed()
    status.value = FeedStatus(stopped = StopReason.Refused)
    pass(20_000)
    compose.onNodeWithText("Paused at YouTube's request").assertIsDisplayed()
  }

  @Test
  fun aPullWithNothingToCheckSaysWhenTheLastCheckWas() {
    val status = mutableStateOf(FeedStatus(updatedAt = System.currentTimeMillis() - 5 * 60_000L))
    var pulls = 0
    launchWithStatus(status, refreshNow = { pulls++ })
    compose.onNode(feedList).performTouchInput { swipeDown() }
    pass(1_000)
    assertEquals(1, pulls)
    compose.onNodeWithText("Updated 5 min ago").assertIsDisplayed()
    pass(3_500)
    compose.onNodeWithText("Updated", substring = true).assertDoesNotExist()
  }

  @Test
  fun comingBackToHomeShowsTheFeedWithoutLoadingAgain() {
    launch()
    compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
    compose.onNode(hasText("Folders") and hasRole(Role.Tab)).performClick()
    compose.waitUntil(FEED) {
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
    compose.awaitNode(hasContentDescription("Play Video 12"), FEED)
    compose.onNode(feedList).performScrollToKey(videoId(6))
    compose.waitForIdle()
    fun top() = compose.onNodeWithContentDescription("Play Video 6").fetchSemanticsNode().boundsInRoot.top
    val before = top()

    graph.seedVideo("v13vvvvvvvv", "Video 13", "UCtest0", at = 13_000L, seconds = 60)
    compose.awaitNode(hasText("1 new video \u2191"), FEED)
    assertEquals(before, top())

    compose.onNodeWithText("1 new video \u2191").performClick()
    compose.awaitNode(hasContentDescription("Play Video 13"), FEED)
    compose.waitUntil(FEED) { compose.onAllNodes(hasText("1 new video \u2191")).fetchSemanticsNodes().isEmpty() }
  }
}
