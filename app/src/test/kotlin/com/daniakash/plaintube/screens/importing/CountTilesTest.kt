package com.daniakash.plaintube.screens.importing

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.ImportPreview
import com.daniakash.plaintube.app.RestorePreview
import com.daniakash.plaintube.app.Route
import com.daniakash.plaintube.modules.takeout.PickedFile
import com.daniakash.plaintube.modules.takeout.draftOf
import com.daniakash.plaintube.modules.takeout.readPicked
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.opened
import com.daniakash.plaintube.testing.sampleBackup
import com.daniakash.plaintube.testing.syntheticSubscriptionsCsv
import com.daniakash.plaintube.testing.testGraph
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val TAKEOUT_LABELS = listOf("1000", "channels", "playlists", "watched")
private val BACKUP_LABELS = listOf("channels", "folders", "playlists")

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
// Legacy graphics measure every letter as one pixel, so no word would ever be too wide.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CountTilesTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch(start: Route) {
    graph = testGraph(folder.root)
    val csv = syntheticSubscriptionsCsv(1000)
    graph.importDraft.value = draftOf(readPicked(listOf(PickedFile("subscriptions.csv") { csv.byteInputStream() })))
    graph.restoreDraft.value = opened(sampleBackup("v2.json"))
    compose.setContent { TestApp(graph, start) }
  }

  private fun assertOnOneLine(text: String) {
    val results = mutableListOf<TextLayoutResult>()
    val node = compose.onNodeWithText(text).assertExists().fetchSemanticsNode()
    compose.runOnIdle { node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results) }
    val layout = results.single()
    assertEquals("$text is on more than one line", 1, layout.lineCount)
    assertFalse("$text is clipped", layout.didOverflowHeight)
  }

  private fun rowsOf(labels: List<String>) =
    labels.map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top }.distinct().size

  @Test
  @Config(fontScale = 2f)
  fun theTakeoutTilesKeepTheirWordsWholeAtTheLargestText() {
    launch(ImportPreview)
    TAKEOUT_LABELS.forEach(::assertOnOneLine)
  }

  @Test
  @Config(fontScale = 2f)
  fun theBackupTilesKeepTheirWordsWholeAtTheLargestText() {
    launch(RestorePreview)
    BACKUP_LABELS.forEach(::assertOnOneLine)
  }

  @Test
  fun theTakeoutTilesShareOneRowAtNormalSize() {
    launch(ImportPreview)
    TAKEOUT_LABELS.forEach(::assertOnOneLine)
    assertEquals(1, rowsOf(TAKEOUT_LABELS - "1000"))
  }

  @Test
  fun theBackupTilesShareOneRowAtNormalSize() {
    launch(RestorePreview)
    BACKUP_LABELS.forEach(::assertOnOneLine)
    assertEquals(1, rowsOf(BACKUP_LABELS))
  }
}
