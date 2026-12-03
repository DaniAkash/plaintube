package com.daniakash.plaintube.screens.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Settings
import com.daniakash.plaintube.modules.data.DeviceStores
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.settings.AppSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.modules.updates.UpdateState
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.awaitSavedQueue
import com.daniakash.plaintube.testing.currentSettings
import com.daniakash.plaintube.testing.currentUpdates
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.opened
import com.daniakash.plaintube.testing.sampleBackup
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testUpdate
import com.daniakash.plaintube.testing.withUpdates
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class DeleteAllTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val updates = MainScope()
  private val cleared = mutableListOf<String>()

  @After
  fun close() {
    updates.cancel()
    endApp(compose.activityRule.scenario, graph)
  }

  private fun launch() {
    val stores =
      DeviceStores(
        clearHttpCache = { cleared += "http" },
        clearImages = { cleared += "images" },
        clearWeb = { cleared += "web" },
      )
    graph =
      testGraph(folder.root)
        .copy(stores = stores)
        .withUpdates(
          updates,
          UpdateState(
            autoCheck = false,
            triedAt = 1,
            answeredAt = 1,
            checkedAt = 1,
            noRelease = true,
            latest = testUpdate(),
            laterAt = 1,
          ),
        )
    graph.restoreDraft.value = opened(sampleBackup("v2.json"))
    graph.seedCreators("Alpha")
    graph.seedFolders("Code")
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 1, seconds = 60)
    runBlocking {
      graph.settings.updateSettings { it.copy(onboarded = true, consentVersion = 1, openInYouTubeApp = true) }
    }
    compose.setContent { TestApp(graph, start = Settings) }
    compose.awaitNode(isHeading("Appearance"))
  }

  private fun deleteRow() = compose.onNode(hasText("Delete all PlainTube data") and hasRole(Role.Button))

  @Test
  fun keepingItChangesNothing() {
    launch()
    deleteRow().performScrollTo().performClick()
    compose.awaitNode(isHeading("Delete all PlainTube data?"))
    compose.onNode(hasText("Your YouTube data is not affected.", substring = true)).assertExists()
    compose.onNode(hasText("Cancel") and hasRole(Role.Button)).performClick()
    compose.waitUntil(5_000) {
      compose.onAllNodes(isHeading("Delete all PlainTube data?")).fetchSemanticsNodes().isEmpty()
    }
    assertEquals(1, runBlocking { graph.library.creators().all() }.size)
  }

  @Test
  fun deletingClearsEveryStoreAndReturnsToWelcome() {
    launch()
    compose.runOnIdle { graph.queue.whenLoaded { graph.queue.set(PlayQueue(listOf("a1aaaaaaaaa", "b1bbbbbbbbb"))) } }
    compose.awaitSavedQueue(graph) { it != null }
    deleteRow().performScrollTo().performClick()
    compose.awaitNode(isHeading("Delete all PlainTube data?"))
    compose.onNode(hasText("Delete") and hasRole(Role.Button)).performClick()

    compose.awaitNode(hasText("PlainTube data deleted"))
    compose.awaitNode(hasText("Get started") and hasRole(Role.Button))
    runBlocking {
      assertTrue(graph.library.creators().all().isEmpty())
      assertTrue(graph.library.library().folders().isEmpty())
      assertTrue(graph.library.videos().get("a1aaaaaaaaa") == null)
    }
    compose.awaitSavedQueue(graph) { it == null }
    assertNull(graph.queue.queue.value)
    assertNull(graph.restoreDraft.value)
    assertEquals(AppSettings(), graph.currentSettings())
    assertEquals(UpdateState(), graph.currentUpdates())
    assertEquals(listOf("http", "images", "web"), cleared)
  }
}
