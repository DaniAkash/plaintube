package com.daniakash.plaintube.screens.importing

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.ImportPreview
import com.daniakash.plaintube.modules.takeout.PickedFile
import com.daniakash.plaintube.modules.takeout.draftOf
import com.daniakash.plaintube.modules.takeout.readPicked
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.currentSettings
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.syntheticChannelIds
import com.daniakash.plaintube.testing.syntheticSubscriptionsCsv
import com.daniakash.plaintube.testing.syntheticTitle
import com.daniakash.plaintube.testing.testGraph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportPreviewTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch(count: Int) {
    graph = testGraph(folder.root)
    val csv = syntheticSubscriptionsCsv(count)
    graph.importDraft.value = draftOf(readPicked(listOf(PickedFile("subscriptions.csv") { csv.byteInputStream() })))
    compose.setContent { TestApp(graph, start = ImportPreview) }
  }

  @Test
  fun previewListsAThousandCreatorsAndAddsTheOnesLeftOn() {
    launch(1000)
    compose.onNodeWithText("Add 1000 channels").assertIsEnabled()
    compose.onNodeWithText("1000").assertExists()

    val last = syntheticTitle(998).trim()
    compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)).performScrollToNode(hasText(last))
    compose.onNode(hasText(last) and hasRole(Role.Switch)).performClick()
    compose.onNode(hasText(last) and hasRole(Role.Switch)).assertIsOff()
    compose.onNodeWithText("Add 999 channels").performClick()

    compose.awaitNode(isHeading("Make a few folders"))
    val followed = runBlocking { graph.library.creators().observeFollowed().first() }
    assertEquals(999, followed.size)
    assertEquals(null, followed.firstOrNull { it.id == syntheticChannelIds(1000)[998] })
    assertNotNull(graph.currentSettings().lastImportAt)
  }

  @Test
  fun switchingEveryoneOffDisablesAdd() {
    launch(48)
    val ids = syntheticChannelIds(48)
    graph.importDraft.value = graph.importDraft.value!!.copy(picked = setOf(ids[0]))
    compose.onNodeWithText("Add 1 channel").assertIsEnabled()
    graph.importDraft.value = graph.importDraft.value!!.copy(picked = emptySet())
    compose.onNodeWithText("Add 0 channels").assertIsNotEnabled()
  }

  @Test
  fun tabsShowPlaylistsHistoryAndFiles() {
    launch(48)
    compose.onNode(hasText("Playlists") and hasRole(Role.Tab)).performClick()
    compose.onNodeWithText("No playlists in this export.").assertExists()
    compose.onNode(hasText("History") and hasRole(Role.Tab)).performClick()
    compose.onNodeWithText("No watch history in this export.").assertExists()
    compose.onNode(hasText("Files") and hasRole(Role.Tab)).performClick()
    compose.onNodeWithText("subscriptions.csv").assertExists()
  }
}
