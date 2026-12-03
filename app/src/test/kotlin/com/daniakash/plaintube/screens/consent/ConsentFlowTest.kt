package com.daniakash.plaintube.screens.consent

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.Consent
import com.daniakash.plaintube.app.Home
import com.daniakash.plaintube.app.Welcome
import com.daniakash.plaintube.app.startRoute
import com.daniakash.plaintube.modules.legal.CONSENT_VERSION
import com.daniakash.plaintube.modules.settings.AppSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.currentSettings
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.testGraph
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConsentFlowTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph

  @After
  fun close() {
    if (::graph.isInitialized) endApp(compose.activityRule.scenario, graph)
  }

  private fun launch(prepare: (AppSettings) -> AppSettings = { it }) {
    graph = testGraph(folder.root)
    runBlocking { graph.settings.updateSettings(prepare) }
    compose.setContent { TestApp(graph, start = startRoute(graph.currentSettings())) }
  }

  private val consentTitle = isHeading("Before you start")
  private val guideTitle = isHeading("Export your subscriptions")
  private val restoreTitle = isHeading("Choose your backup")

  @Test
  fun importStartsWithConsentAndAgreeingIsStored() {
    launch()
    compose.onNodeWithText("Get started").performClick()
    compose.awaitNode(consentTitle)
    compose.onNode(guideTitle).assertDoesNotExist()
    assertEquals(0, graph.currentSettings().consentVersion)

    compose.onNodeWithText("Agree and continue").performClick()
    compose.awaitNode(guideTitle)
    assertEquals(CONSENT_VERSION, graph.currentSettings().consentVersion)
  }

  @Test
  fun backFromConsentReturnsToWelcomeWithoutImporting() {
    launch()
    compose.onNodeWithText("Get started").performClick()
    compose.awaitNode(consentTitle)
    compose.onNodeWithContentDescription("Back").performClick()
    compose.onNodeWithText("Get started").assertIsDisplayed()
    compose.onNode(guideTitle).assertDoesNotExist()
    assertEquals(0, graph.currentSettings().consentVersion)
  }

  @Test
  fun consentLinksToAllFourLegalTexts() {
    launch()
    compose.onNodeWithText("Get started").performClick()
    compose.awaitNode(consentTitle)
    listOf(
        "PlainTube privacy policy",
        "PlainTube terms of use",
        "YouTube Terms of Service",
        "Google Privacy Policy",
      )
      .forEach { compose.onNode(hasText(it) and hasRole(Role.Button)).performScrollTo().assertIsDisplayed() }

    compose.onNode(hasText("PlainTube privacy policy") and hasRole(Role.Button)).performClick()
    compose.onNode(isHeading("Deleting your data")).assertExists()
    compose.onNodeWithText("Close").performScrollTo().performClick()
    compose.onNode(isHeading("Deleting your data")).assertDoesNotExist()
  }

  @Test
  fun agreedUsersGoStraightToTheGuide() {
    launch { it.copy(consentVersion = CONSENT_VERSION) }
    compose.onNodeWithText("Get started").performClick()
    compose.awaitNode(guideTitle)
    compose.onNode(consentTitle).assertDoesNotExist()
  }

  @Test
  fun restoringABackupAsksForConsentFirstAndSkipsTheTakeoutGuide() {
    launch()
    compose.onNodeWithText("Restore a backup").performClick()
    compose.awaitNode(consentTitle)
    compose.onNode(restoreTitle).assertDoesNotExist()

    compose.onNodeWithText("Agree and continue").performClick()
    compose.awaitNode(restoreTitle)
    compose.onNode(guideTitle).assertDoesNotExist()
    assertEquals(CONSENT_VERSION, graph.currentSettings().consentVersion)

    compose.onNodeWithContentDescription("Back").performClick()
    compose.onNodeWithText("Get started").assertIsDisplayed()
  }

  @Test
  fun agreedUsersGoStraightToChoosingTheirBackup() {
    launch { it.copy(consentVersion = CONSENT_VERSION) }
    compose.onNodeWithText("Restore a backup").performClick()
    compose.awaitNode(restoreTitle)
    compose.onNode(consentTitle).assertDoesNotExist()
  }

  @Test
  fun aNewerPolicyAsksAgainBeforeHome() {
    assertEquals(Welcome, startRoute(AppSettings()))
    assertEquals(Consent, startRoute(AppSettings(onboarded = true, consentVersion = CONSENT_VERSION - 1)))
    assertEquals(Home, startRoute(AppSettings(onboarded = true, consentVersion = CONSENT_VERSION)))
  }
}
