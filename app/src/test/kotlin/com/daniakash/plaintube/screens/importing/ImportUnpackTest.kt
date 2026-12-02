package com.daniakash.plaintube.screens.importing

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.ImportUnpack
import com.daniakash.plaintube.modules.takeout.PickedFile
import com.daniakash.plaintube.modules.takeout.draftOf
import com.daniakash.plaintube.modules.takeout.readPicked
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.syntheticSubscriptionsCsv
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.zipOf
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class ImportUnpackTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val root = "Takeout/YouTube and YouTube Music/"

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch() {
    graph = testGraph(folder.root)
    val zip =
      zipOf(
        mapOf(
          root + "subscriptions/subscriptions.csv" to syntheticSubscriptionsCsv(60),
          root + "playlists/playlists.csv" to
            "Playlist ID,Add new videos to top,Playlist Title (Original),Playlist Title (Original) Language\n" +
              "PLsynthetic000000000000001,False,Things to cook,en\n",
        ),
      )
    graph.importDraft.value = draftOf(readPicked(listOf(PickedFile("takeout.zip") { zip.inputStream() })))
    compose.mainClock.autoAdvance = false
    compose.setContent { TestApp(graph, start = ImportUnpack) }
    compose.mainClock.advanceTimeBy(500)
  }

  @Test
  fun theBoxOpensThenNamesWhatItFound() {
    launch()
    compose.onNodeWithText("Opening your export").assertExists()
    compose.onNode(hasText("Skip") and hasRole(Role.Button)).assertExists()

    compose.mainClock.advanceTimeBy(6_000)
    compose.onNodeWithText("60 channels found").assertExists()
    compose.onNodeWithText("playlists.csv").assertExists()
    compose.onNodeWithText("1 playlist").assertExists()
    compose.onNode(hasText("Continue") and hasRole(Role.Button)).assertExists()
  }

  @Test
  fun skipJumpsToTheEndAndShowsThePreview() {
    launch()
    compose.onNode(hasText("Skip") and hasRole(Role.Button)).performClick()
    compose.mainClock.autoAdvance = true
    compose.awaitNode(isHeading("Review your import"))
  }
}
