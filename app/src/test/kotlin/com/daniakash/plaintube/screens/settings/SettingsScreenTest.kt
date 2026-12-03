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
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.currentSettings
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.testGraph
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

  @After fun close() = endApp(compose.activityRule.scenario, graph)

  private fun launch() {
    graph = testGraph(folder.root)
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
