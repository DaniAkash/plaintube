package com.daniakash.plaintube.screens.settings

import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Settings
import com.daniakash.plaintube.modules.legal.YOUTUBE_TERMS_URL
import com.daniakash.plaintube.modules.settings.ThemeMode
import com.daniakash.plaintube.modules.updates.UpdateFetch
import com.daniakash.plaintube.modules.updates.UpdateState
import com.daniakash.plaintube.modules.updates.changeUpdateState
import com.daniakash.plaintube.modules.updates.encodeManifest
import com.daniakash.plaintube.modules.updates.gitHubUpdateSource
import com.daniakash.plaintube.modules.updates.updateHttpClient
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.TestInstalled
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.awaitUpdates
import com.daniakash.plaintube.testing.currentSettings
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.testGraph
import com.daniakash.plaintube.testing.testUpdate
import com.daniakash.plaintube.testing.withUpdates
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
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
class SettingsScreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val updates = MainScope()

  @After
  fun close() {
    updates.cancel()
    endApp(compose.activityRule.scenario, graph)
  }

  private fun launch(prepare: (AppGraph) -> AppGraph = { it }) {
    graph = prepare(testGraph(folder.root))
    compose.setContent { TestApp(graph, start = Settings) }
    compose.awaitNode(isHeading("Appearance"))
  }

  @Test
  fun saysWhatPlainTubeIsAndIsNot() {
    launch()
    compose.onNodeWithText("PlainTube is not affiliated with or endorsed by YouTube.").assertExists()
    compose.onNode(hasText("This limit is PlainTube's choice, not YouTube's.", substring = true)).assertExists()
    compose.onNode(hasText("Open YouTube") and hasRole(Role.Button)).assertExists()
    compose.onNode(hasText("public feed on youtube.com while the app is open", substring = true)).assertExists()
    compose
      .onNode(hasContentDescription("developed with YouTube, opens YouTube") and hasRole(Role.Button))
      .assertExists()
  }

  private fun openedAddress(): String? =
    shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity?.dataString

  private fun tap(text: String) =
    compose.onNode(hasText(text) and hasRole(Role.Button)).performScrollTo().performClick()

  private fun updateRow(line: String) = hasText("Update") and hasText(line) and hasRole(Role.Button)

  @Test
  fun gitHubIsWhereToGetItAndWhereTheSourceIs() {
    launch()
    tap("Where to get it")
    assertEquals("https://github.com/DaniAkash/plaintube/releases", openedAddress())
    tap("Source code")
    assertEquals("https://github.com/DaniAkash/plaintube", openedAddress())
  }

  @Test
  fun checkNowFindsAnUpdateAndTheRowOpensIt() {
    launch { it.withUpdates(updates, UpdateState(), { UpdateFetch.Latest(testUpdate()) }) }
    compose.onNode(updateRow("Not checked yet")).assertExists()
    tap("Check now")
    compose.awaitNode(updateRow("0.2.0 is out"))
    tap("Update")
    compose.awaitNode(isHeading("PlainTube 0.2.0"))
    tap("Remind me in a week")
    compose.awaitUpdates(graph) { it.laterAt != null }
    compose.onNode(updateRow("0.2.0 is out")).assertExists()
  }

  @Test
  fun checkNowSaysWhenNothingIsNew() {
    launch {
      it.withUpdates(updates, UpdateState(), { UpdateFetch.Latest(testUpdate(versionCode = 1, versionName = "0.1.0")) })
    }
    tap("Check now")
    compose.awaitNode(updateRow("Up to date"))
    compose.onNodeWithText("Last check", substring = true).assertExists()
  }

  @Test
  fun checkNowSaysWhenItFailedAndKeepsAKnownUpdate() {
    launch { it.withUpdates(updates, UpdateState(), { UpdateFetch.Unusable("HTTP 500") }) }
    tap("Check now")
    compose.awaitNode(updateRow("Couldn't check for updates"))

    runBlocking { graph.settings.changeUpdateState { it.copy(latest = testUpdate()) } }
    compose.awaitNode(updateRow("0.2.0 is out"))
    compose.onNodeWithText("Couldn't check for updates").assertExists()
  }

  @Test
  fun checkNowSaysUpToDateWhileNoReleaseIsPublished() {
    launch { it.withUpdates(updates, UpdateState(), { UpdateFetch.NoRelease }) }
    tap("Check now")
    compose.awaitNode(updateRow("Up to date"))
    compose.onNodeWithText("Couldn't check for updates").assertDoesNotExist()
    compose.onNodeWithText("Last check", substring = true).assertDoesNotExist()
  }

  @Test
  fun theRowSaysWhenTheUpdateNeedsANewerAndroid() {
    launch { it.withUpdates(updates, UpdateState(latest = testUpdate(minSdk = TestInstalled.sdk + 1))) }
    compose.onNode(updateRow("0.2.0 needs a newer Android")).assertExists()
  }

  @Test
  fun withTheSwitchOffOnlyCheckNowReachesTheServer() {
    MockWebServer().use { server ->
      server.start()
      server.enqueue(MockResponse.Builder().body(encodeManifest(testUpdate())).build())
      val client = lazy { updateHttpClient(OkHttpClient()) }
      launch { it.withUpdates(updates, UpdateState(), gitHubUpdateSource(client, server.url("/"))) }
      val switch = compose.onNode(hasText("Check for updates") and hasRole(Role.Switch))
      switch.performScrollTo().assertIsOn().performClick()
      compose.awaitUpdates(graph) { !it.autoCheck }
      compose.runOnIdle { graph.updates.checkIfDue() }
      compose.waitForIdle()
      assertEquals(0, server.requestCount)

      tap("Check now")
      compose.awaitNode(updateRow("0.2.0 is out"))
      assertEquals(1, server.requestCount)
      switch.assertIsOff()
    }
  }

  @Test
  fun switchesAndTheThemeChoiceChangeSettings() {
    launch()
    val handoff = compose.onNode(hasText("Open videos in the YouTube app") and hasRole(Role.Switch))
    handoff.performScrollTo().assertIsOff().performClick()
    compose.waitUntil(5_000) { graph.currentSettings().openInYouTubeApp }

    compose.onNode(hasText("Dark") and hasRole(Role.RadioButton)).performScrollTo().performClick()
    compose.waitUntil(5_000) { graph.currentSettings().themeMode == ThemeMode.Dark }
    compose.awaitNode(hasText("Dark") and hasRole(Role.RadioButton) and isSelected())
  }

  @Test
  fun pictureInPictureIsOnByDefaultAndCanBeTurnedOff() {
    shadowOf(ApplicationProvider.getApplicationContext<Application>().packageManager)
      .setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
    launch()
    val pip = compose.onNode(hasText("Picture-in-picture") and hasRole(Role.Switch))
    pip.performScrollTo().assertIsOn()
    compose.onNode(hasText("Grey area", substring = true, ignoreCase = true)).assertDoesNotExist()
    pip.performClick()
    compose.waitUntil(5_000) { !graph.currentSettings().pictureInPicture }
  }

  @Test
  fun noPictureInPictureSwitchWhereThePhoneHasNone() {
    shadowOf(ApplicationProvider.getApplicationContext<Application>().packageManager)
      .setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, false)
    launch()
    compose.onNode(hasText("Open videos in the YouTube app") and hasRole(Role.Switch)).performScrollTo()
    compose.onNode(hasText("Picture-in-picture") and hasRole(Role.Switch)).assertDoesNotExist()
  }

  @Test
  fun legalLinksOpenTheTextsAndYouTubesTerms() {
    launch()
    compose.onNode(hasText("PlainTube privacy policy") and hasRole(Role.Button)).performScrollTo().performClick()
    compose.awaitNode(isHeading("PlainTube privacy policy"))
    compose.onNode(hasText("Close") and hasRole(Role.Button)).performScrollTo().performClick()

    compose.onNode(hasText("YouTube Terms of Service") and hasRole(Role.Button)).performScrollTo().performClick()
    val started = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
    assertEquals(YOUTUBE_TERMS_URL, started.dataString)
  }
}
