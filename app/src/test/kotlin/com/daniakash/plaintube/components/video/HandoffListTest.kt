package com.daniakash.plaintube.components.video

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Home
import com.daniakash.plaintube.app.PlaylistDetail
import com.daniakash.plaintube.app.Route
import com.daniakash.plaintube.modules.db.createPlaylist
import com.daniakash.plaintube.modules.handoff.YOUTUBE_PACKAGE
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.writeQueue
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.awaitSavedQueue
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.loadedQueue
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testPlayer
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
class HandoffListTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val player by lazy { testPlayer(compose.activity) }
  private val queue = PlayQueue((1..60).map(::id), index = 2)

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun id(n: Int) = "v%09d0".format(n)

  private fun launch(queue: PlayQueue?, start: suspend AppGraph.() -> Route = { Home }) {
    val empty = testGraph(folder.root)
    empty.seedCreators("Alpha")
    (1..60).forEach { empty.seedVideo(id(it), "Video $it", "UCtest0", at = it.toLong(), seconds = 60) }
    val route = runBlocking {
      queue?.let { empty.library.writeQueue(it, null) }
      empty.start()
    }
    graph = empty.copy(queue = loadedQueue(empty.library))
    compose.setContent { TestApp(graph, start = route, player = player) }
  }

  private fun openQueueSheet() {
    compose.onNode(hasText("Open queue in YouTube") and hasRole(Role.Button)).performClick()
    compose.awaitNode(isHeading("Open queue in YouTube"))
  }

  private fun chip(text: String) = compose.onNode(hasText(text) and hasRole(Role.Tab))

  /** Presses Open YouTube and returns the videos the YouTube app was asked to open, in order. */
  private fun opened(): List<String> {
    compose.onNode(hasText("Open YouTube") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.waitForIdle()
    val started = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
    assertEquals(YOUTUBE_PACKAGE, started.`package`)
    return started.dataString!!.substringAfter("https://www.youtube.com/watch_videos?video_ids=").split(",")
  }

  private fun watched(): List<String> = runBlocking { graph.library.history().observe().first().map { it.videoId } }

  @Test
  fun aLongQueueOpensInPartsAndTheQueueStaysAsItWas() {
    launch(queue)
    compose.awaitNode(hasContentDescription("Open queue"))
    compose.onNode(hasContentDescription("Open queue")).performClick()
    compose.awaitNode(hasText("60 videos. Opens up to 50 at a time."))
    openQueueSheet()
    compose.onNodeWithText("50 videos, in this order. PlainTube pauses.").assertExists()
    chip("All 60").assertIsSelected()
    chip("1 to 50").assertIsSelected()
    assertEquals((1..50).map(::id), opened())
    compose.waitUntil(5_000) { watched() == listOf(id(1)) }
    compose.awaitSavedQueue(graph) { it == queue }

    openQueueSheet()
    chip("51 to 60").assertIsSelected()
    compose.onNodeWithText("10 videos, in this order. PlainTube pauses.").assertExists()
    assertEquals((51..60).map(::id), opened())
    openQueueSheet()
    chip("1 to 50").assertIsSelected()
  }

  @Test
  fun fromThisVideoOnIsRememberedForTheNextTime() {
    launch(queue)
    compose.awaitNode(hasContentDescription("Open queue"))
    compose.onNode(hasContentDescription("Open queue")).performClick()
    compose.awaitNode(hasText("Open queue in YouTube"))
    openQueueSheet()
    chip("From this video on, 58").performClick()
    chip("All 60").assertIsNotSelected()
    assertEquals((3..52).map(::id), opened())
    openQueueSheet()
    chip("From this video on, 58").assertIsSelected()
    chip("51 to 58").assertIsSelected()
    compose.onNode(hasText("Cancel") and hasRole(Role.Button)).performClick()
  }

  @Test
  fun aPlaylistOpensInItsOrderWithoutIdsThatCannotBeRight() {
    launch(queue = null) {
      PlaylistDetail(library.createPlaylist("Rain", now = 1, videoIds = listOf(id(3), "aaaaaaaaaaa", id(1), id(2))))
    }
    compose.awaitNode(hasText("Open playlist in YouTube"))
    compose.onNodeWithText("Plays there in this order. It is not saved to your YouTube account.").assertExists()
    compose.onNodeWithText("Open playlist in YouTube").performScrollTo().performClick()
    compose.awaitNode(isHeading("Open Rain in YouTube"))
    compose.onNode(hasText("From this video on", substring = true)).assertDoesNotExist()
    compose.awaitNode(hasText("Video 3"))
    assertEquals(listOf(id(3), id(1), id(2)), opened())
    compose.waitUntil(5_000) { watched() == listOf(id(3)) }
  }
}
