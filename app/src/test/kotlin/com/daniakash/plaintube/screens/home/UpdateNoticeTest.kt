package com.daniakash.plaintube.screens.home

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Consent
import com.daniakash.plaintube.app.Home
import com.daniakash.plaintube.app.ImportGuide
import com.daniakash.plaintube.app.Route
import com.daniakash.plaintube.modules.playback.PlaybackState
import com.daniakash.plaintube.modules.updates.UpdateFetch
import com.daniakash.plaintube.modules.updates.UpdateManifest
import com.daniakash.plaintube.modules.updates.UpdateState
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.TestInstalled
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.currentUpdates
import com.daniakash.plaintube.testing.dockPlayer
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.file
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.playerPlays
import com.daniakash.plaintube.testing.playerReports
import com.daniakash.plaintube.testing.seedCreators
import com.daniakash.plaintube.testing.seedFolders
import com.daniakash.plaintube.testing.seedVideo
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testPlayer
import com.daniakash.plaintube.testing.testUpdate
import com.daniakash.plaintube.testing.withUpdates
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val FEED = 20_000L
private const val CARD = "PlainTube 0.2.0 is out"
private const val GEAR_WITH_DOT = "About and settings, update available"

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class UpdateNoticeTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val updates = MainScope()
  private val player by lazy { testPlayer(compose.activity) }

  @After
  fun close() {
    updates.cancel()
    endApp(compose.activityRule.scenario, graph)
  }

  private fun launch(known: UpdateManifest?, start: Route = Home) {
    graph =
      testGraph(folder.root).withUpdates(updates, UpdateState(latest = known)) { UpdateFetch.Latest(testUpdate()) }
    graph.seedCreators("Alpha")
    graph.file(graph.seedFolders("Space").single(), 0)
    graph.seedVideo("a1aaaaaaaaa", "Rockets", "UCtest0", at = 300, seconds = 100)
    compose.setContent { TestApp(graph, start = start, player = player) }
    if (start == Home) compose.awaitNode(hasContentDescription("Play Rockets"), FEED)
  }

  private fun tap(key: String) = compose.onNode(hasText(key) and hasRole(Role.Button)).performScrollTo().performClick()

  private fun awaitGone(text: String) =
    compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty() }

  private fun openSheet() {
    tap("Get update")
    compose.awaitNode(isHeading("PlainTube 0.2.0"))
  }

  private fun leaveAndComeBack() {
    compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
    compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    compose.waitForIdle()
  }

  @Test
  fun aKnownUpdateShowsOnOpenAndLaterHidesOnlyTheCard() {
    launch(testUpdate())
    compose.onNode(isHeading(CARD)).assertExists()
    compose.onNodeWithText("Folders can be shared as a file. Faster start on older phones.").assertExists()
    compose.onNodeWithContentDescription(GEAR_WITH_DOT).assertExists()

    tap("Later")
    awaitGone(CARD)
    compose.onNodeWithContentDescription(GEAR_WITH_DOT).assertExists()
    assertNotNull(graph.currentUpdates().laterAt)
    leaveAndComeBack()
    compose.onNodeWithText(CARD).assertDoesNotExist()
  }

  @Test
  fun theSheetSaysWhatIsNewAndOpensTheReleasePage() {
    launch(testUpdate())
    openSheet()
    compose.onNode(isHeading("What's new")).assertExists()
    compose.onNodeWithText("Folders can be shared as a file").assertExists()
    compose.onNodeWithText("4.1 MB · 12 January 2027. You have 0.1.0.").assertExists()

    tap("Open the download page")
    val started = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
    assertEquals("https://github.com/DaniAkash/plaintube/releases/tag/v0.2.0", started.dataString)
    awaitGone("What's new")
  }

  @Test
  fun skippingHidesTheCardAndTheDot() {
    launch(testUpdate())
    openSheet()
    tap("Skip this version")
    awaitGone(CARD)
    compose.awaitNode(hasContentDescription("About and settings"))
    assertEquals(2L, graph.currentUpdates().skipped)
  }

  @Test
  fun anImportantUpdateCannotBeSkipped() {
    launch(testUpdate(important = true))
    openSheet()
    compose.onNodeWithText("Skip this version").assertDoesNotExist()
    tap("Remind me tomorrow")
    awaitGone(CARD)
    assertNotNull(graph.currentUpdates().laterAt)
  }

  @Test
  fun anUpdateForNewerAndroidShowsNothingOnHome() {
    launch(testUpdate(minSdk = TestInstalled.sdk + 1))
    compose.onNodeWithText(CARD).assertDoesNotExist()
    compose.onNodeWithContentDescription("About and settings").assertExists()
  }

  @Test
  fun anUpdateFoundWhileLookingShowsTheDotNowAndTheCardOnTheNextVisit() {
    launch(known = null)
    fun top() = compose.onNodeWithContentDescription("Play Rockets").fetchSemanticsNode().positionInRoot.y
    val before = top()
    compose.runOnIdle { graph.updates.checkNow() }
    compose.awaitNode(hasContentDescription(GEAR_WITH_DOT))
    compose.waitForIdle()
    compose.onNodeWithText(CARD).assertDoesNotExist()
    assertEquals(before, top())

    leaveAndComeBack()
    compose.awaitNode(isHeading(CARD))
  }

  @Test
  fun aPlayingVideoTakesTheCardAwayUntilTheNextVisit() {
    launch(testUpdate())
    compose.onNodeWithContentDescription("Play Rockets").performClick()
    compose.playerPlays(player, "a1aaaaaaaaa")
    compose.dockPlayer()
    compose.onNodeWithText(CARD).assertDoesNotExist()

    compose.playerReports(player, PlaybackState.Paused)
    compose.onNodeWithText(CARD).assertDoesNotExist()
    assertNull(graph.currentUpdates().laterAt)

    leaveAndComeBack()
    compose.awaitNode(isHeading(CARD))
  }

  @Test
  fun noCardWhileAgreeing() {
    launch(testUpdate(), start = Consent)
    compose.awaitNode(hasText("Agree and continue"))
    compose.onNodeWithText(CARD).assertDoesNotExist()
  }

  @Test
  fun noCardDuringTheImport() {
    launch(testUpdate(), start = ImportGuide)
    compose.awaitNode(hasText("I have my file"))
    compose.onNodeWithText(CARD).assertDoesNotExist()
  }
}
