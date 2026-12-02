package com.daniakash.plaintube.components.video

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Creator
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.handoff.YOUTUBE_PACKAGE
import com.daniakash.plaintube.modules.playback.PlayRequest
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class VideoMenuTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val plays = mutableListOf<PlayRequest>()

  @After fun close() = graph.library.close()

  private fun launch(openInApp: Boolean = false) {
    graph = testGraph(folder.root)
    graph.seedCreators("Alpha", "Beta")
    val (curiosity) = graph.seedFolders("Curiosity", "Code")
    graph.file(curiosity, 0)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    if (openInApp) runBlocking { graph.settings.updateSettings { it.copy(openInYouTubeApp = true) } }
    compose.setContent { TestApp(graph, start = Creator("UCtest0"), onPlay = { plays += it }) }
    compose.awaitNode(hasContentDescription("More options"))
  }

  private fun openMenu() {
    compose.onAllNodesWithContentDescription("More options").onFirst().performScrollTo().performClick()
    compose.awaitNode(isHeading("Rockets"))
  }

  private fun item(text: String) = compose.onNode(hasText(text) and hasRole(Role.Button))

  private fun playlist(name: String): List<String> = runBlocking {
    graph.library
      .playlists()
      .all()
      .firstOrNull { it.name == name }
      ?.let { graph.library.playlists().videoIds(it.id) }
      .orEmpty()
  }

  private fun watchLater(): List<String> = runBlocking {
    graph.library.playlists().watchLater()?.let { graph.library.playlists().videoIds(it.id) }.orEmpty()
  }

  private fun watched(): List<String> = runBlocking { graph.library.history().observe().first().map { it.videoId } }

  @Test
  fun theMenuOffersEveryActionAndMarksWatched() {
    launch()
    openMenu()
    listOf(
        "Play next",
        "Add to a playlist",
        "Save to a folder",
        "Watch later",
        "Mark as watched",
        "Go to Alpha",
        "Open in the YouTube app",
      )
      .forEach { item(it).assertExists() }
    item("Mark as watched").performClick()
    compose.waitUntil(5_000) { watched() == listOf("a1aaaaaaaaa") }

    openMenu()
    item("Mark as not watched").performClick()
    compose.waitUntil(5_000) { watched().isEmpty() }
  }

  @Test
  fun watchLaterSavesAndRemovesFromTheMenu() {
    launch()
    openMenu()
    item("Watch later").performClick()
    compose.awaitNode(hasText("Saved to Watch later"))
    compose.waitUntil(5_000) { watchLater() == listOf("a1aaaaaaaaa") }

    openMenu()
    item("Remove from Watch later").performClick()
    compose.awaitNode(hasText("Removed from Watch later"))
    compose.waitUntil(5_000) { watchLater().isEmpty() }
  }

  @Test
  fun addToAPlaylistTicksPlaylistsAndStartsANewOne() {
    launch()
    runBlocking { graph.library.createPlaylist("Mix", now = 1) }
    openMenu()
    item("Add to a playlist").performClick()
    compose.awaitNode(isHeading("Add to a playlist"))
    compose.awaitNode(hasText("Mix") and hasRole(Role.Checkbox))
    compose.onNode(hasText("Mix") and hasRole(Role.Checkbox)).assertIsOff().performClick()
    compose.waitUntil(5_000) { playlist("Mix") == listOf("a1aaaaaaaaa") }
    compose.awaitNode(hasText("Mix") and hasRole(Role.Checkbox) and isOn())

    compose.onNode(hasContentDescription("New playlist name")).performTextInput("Road trip")
    item("Add").performClick()
    compose.awaitNode(hasText("Added to Road trip"))
    compose.waitUntil(5_000) { playlist("Road trip") == listOf("a1aaaaaaaaa") }

    openMenu()
    item("Add to a playlist").performClick()
    compose.awaitNode(hasText("Mix") and hasRole(Role.Checkbox) and isOn())
    compose.onNode(hasText("Mix") and hasRole(Role.Checkbox)).performClick()
    compose.waitUntil(5_000) { playlist("Mix").isEmpty() }
  }

  @Test
  fun aVideoCanBeKeptInAFolderItsCreatorIsNotIn() {
    launch()
    openMenu()
    item("Save to a folder").performClick()
    compose.awaitNode(isHeading("Save to a folder"))
    compose.awaitNode(hasText("Curiosity") and hasRole(Role.Checkbox) and isOn())

    val viaCreator = compose.onNode(hasText("Curiosity") and hasRole(Role.Checkbox))
    viaCreator.assertIsOn().assertIsNotEnabled()
    compose.onNodeWithText("Via creator").assertExists()
    val code = compose.onNode(hasText("Code") and hasRole(Role.Checkbox))
    code.assertIsOff().assertIsEnabled().performClick()
    compose.waitUntil(5_000) { runBlocking { graph.library.pins().observeFolderIds("a1aaaaaaaaa").first() }.size == 1 }
    compose.awaitNode(hasText("Code") and hasRole(Role.Checkbox) and isOn())
    compose.onNode(hasText("Done") and hasRole(Role.Button)).performClick()
  }

  @Test
  fun playNextWithNothingPlayingStartsTheVideo() {
    launch()
    openMenu()
    item("Play next").performClick()
    compose.awaitNode(hasContentDescription("Dock the player"))
    assertEquals(listOf("a1aaaaaaaaa"), plays.single().videoIds)
  }

  @Test
  fun openInTheYouTubeAppHandsTheVideoOver() {
    launch()
    openMenu()
    item("Open in the YouTube app").performClick()
    compose.awaitNode(isHeading("Open in the YouTube app"))
    compose.onNodeWithText("PlainTube hands this video to the YouTube app.", substring = true).assertExists()
    item("Stay here").assertExists()
    item("Open the YouTube app").performClick()

    val started = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
    assertEquals(YOUTUBE_PACKAGE, started.`package`)
    assertEquals("https://www.youtube.com/watch?v=a1aaaaaaaaa", started.dataString)
    compose.waitUntil(5_000) { watched() == listOf("a1aaaaaaaaa") }
  }

  @Test
  fun withTheSettingOnPlayingAsksFirstAndCanStillPlayHere() {
    launch(openInApp = true)
    compose.onNode(hasText("Rockets") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.awaitNode(isHeading("Open in the YouTube app"))
    compose.onNodeWithText("You chose to open videos in the YouTube app.", substring = true).assertExists()

    item("Play here instead").performClick()
    compose.awaitNode(hasContentDescription("Dock the player"))
  }
}
