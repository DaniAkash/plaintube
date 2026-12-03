package com.daniakash.plaintube.screens.folders

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Folders
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.dockPlayer
import com.daniakash.plaintube.testing.endApp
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class FoldersScreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val plays = mutableListOf<PlayRequest>()

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch(seed: AppGraph.() -> Unit) {
    graph = testGraph(folder.root)
    graph.seed()
    compose.setContent { TestApp(graph, start = Folders, onPlay = { plays += it }) }
  }

  @Test
  fun noFoldersOffersToCreateOne() {
    launch {}
    compose.awaitNode(hasText("No folders yet"))
    compose.onNodeWithText("New folder").performClick()
    compose.awaitNode(isHeading("New folder"))
  }

  @Test
  fun shelfStepsOpensAndPlaysAFolder() {
    launch {
      seedCreators("Alpha", "Beta")
      val ids = seedFolders("Curiosity", "Code", "Kitchen")
      file(ids[0], 0)
      seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    }
    compose.awaitNode(hasText("1 unsorted channel"))
    compose.onNode(hasText("Code") and hasText("0 channels, 0 videos")).assertExists()
    compose.onNodeWithContentDescription("Previous folder").performClick()
    compose.awaitNode(hasText("1 channel, 1 video"))
    compose.onNode(hasText("Play all") and hasRole(Role.Button)).performClick()
    compose.waitUntil(5_000) { plays.isNotEmpty() }
    assertEquals(listOf("a1aaaaaaaaa"), plays.single().videoIds)
    compose.dockPlayer()

    compose.onNode(hasText("Open folder") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("Curiosity"))
  }

  @Test
  fun gridOpensAnyFolderAndTheBannerOpensSorting() {
    launch {
      seedCreators("Alpha")
      seedFolders("Curiosity", "Code")
    }
    compose.awaitNode(hasText("1 unsorted channel"))
    compose.onNode(hasText("Code") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.awaitNode(isHeading("Code"))
  }

  @Test
  fun shelfSwipesToAFolderAndOpensTheOneInFront() {
    launch {
      seedCreators("Alpha")
      seedFolders("Curiosity", "Code", "Kitchen")
    }
    compose.awaitNode(hasContentDescription("Folder shelf"))
    compose.onNodeWithContentDescription("Next folder").assertIsEnabled()
    compose.onNodeWithContentDescription("Folder shelf").performTouchInput {
      swipeLeft(startX = centerX, endX = centerX - 130.dp.toPx(), durationMillis = 400)
    }
    compose.waitUntil(5_000) {
      compose.onAllNodes(hasContentDescription("Next folder") and isNotEnabled()).fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNode(hasContentDescription("Kitchen") and hasClickAction()).performClick()
    compose.awaitNode(isHeading("Kitchen"))
  }

  /** Runs the screen reader action labelled [label], as TalkBack's actions menu would. */
  private fun SemanticsNodeInteraction.customAction(label: String) {
    val action = fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
    compose.runOnIdle { action.action() }
  }

  private fun folderOrder() = runBlocking { graph.library.folders().observeSummaries().first().map { it.folder.name } }

  private fun card(name: String) =
    compose.onNode(hasText(name) and hasRole(Role.Button) and hasText("channels", substring = true))

  @Test
  fun screenReadersMoveAFolderAndHomesTabsFollow() {
    launch { seedFolders("Curiosity", "Code", "Kitchen") }
    compose.awaitNode(hasText("Hold and drag to reorder"))
    card("Kitchen").performScrollTo().customAction("Move up")
    compose.waitUntil(5_000) { folderOrder() == listOf("Curiosity", "Kitchen", "Code") }
    card("Curiosity").performScrollTo().customAction("Move down")
    compose.waitUntil(5_000) { folderOrder() == listOf("Kitchen", "Curiosity", "Code") }

    compose.onNode(hasText("Home") and hasRole(Role.Tab)).performClick()
    compose.awaitNode(hasText("Kitchen") and hasRole(Role.Tab))
    val left = { name: String -> compose.onNode(hasText(name) and hasRole(Role.Tab)).getBoundsInRoot().left }
    assertTrue(left("All") < left("Kitchen"))
    assertTrue(left("Kitchen") < left("Curiosity"))
    assertTrue(left("Curiosity") < left("Code"))
  }

  @Test
  fun holdingAFolderAndDraggingItOverAnotherSavesTheNewOrder() {
    launch { seedFolders("Curiosity", "Code", "Kitchen") }
    compose.awaitNode(hasText("Hold and drag to reorder"))
    card("Kitchen").performScrollTo()
    val target = card("Curiosity").getBoundsInRoot()
    val from = card("Code").getBoundsInRoot()
    card("Code").performTouchInput { down(center) }
    compose.mainClock.advanceTimeBy(1_000)
    card("Code").performTouchInput {
      val goal = Offset((target.left - from.left).toPx(), (target.top - from.top).toPx()) + center
      repeat(10) { step -> moveTo(center + (goal - center) * ((step + 1) / 10f)) }
      up()
    }
    compose.waitUntil(5_000) { folderOrder() == listOf("Code", "Curiosity", "Kitchen") }
  }
}
