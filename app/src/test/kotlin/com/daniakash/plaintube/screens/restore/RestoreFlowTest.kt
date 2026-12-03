package com.daniakash.plaintube.screens.restore

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.app.RestorePreview
import com.daniakash.plaintube.app.Route
import com.daniakash.plaintube.app.Settings
import com.daniakash.plaintube.app.Welcome
import com.daniakash.plaintube.modules.data.Backup
import com.daniakash.plaintube.modules.db.createFolder
import com.daniakash.plaintube.modules.feeds.NoFeedRefresh
import com.daniakash.plaintube.modules.legal.CONSENT_VERSION
import com.daniakash.plaintube.modules.settings.AppSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.testing.PHONE
import com.daniakash.plaintube.testing.TestApp
import com.daniakash.plaintube.testing.awaitNode
import com.daniakash.plaintube.testing.currentSettings
import com.daniakash.plaintube.testing.endApp
import com.daniakash.plaintube.testing.hasRole
import com.daniakash.plaintube.testing.isHeading
import com.daniakash.plaintube.testing.madeByUser
import com.daniakash.plaintube.testing.opened
import com.daniakash.plaintube.testing.sampleBackup
import com.daniakash.plaintube.testing.testGraph
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
class RestoreFlowTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
  @get:Rule val folder = TemporaryFolder()

  private lateinit var graph: AppGraph
  private val other = CoroutineScope(Dispatchers.IO)
  private var checks = 0

  @After
  fun close() {
    other.cancel()
    endApp(compose.activityRule.scenario, graph)
  }

  private fun launch(
    start: Route = Settings,
    settings: AppSettings = AppSettings(onboarded = true, consentVersion = CONSENT_VERSION),
    seed: suspend AppGraph.() -> Unit = {},
  ) {
    val feeds =
      NoFeedRefresh.copy(
        refreshIfStale = {
          checks++
          null
        },
      )
    graph = testGraph(folder.root).copy(feeds = feeds)
    runBlocking {
      graph.settings.updateSettings { settings }
      graph.seed()
    }
    compose.setContent { TestApp(graph, start = start) }
  }

  private fun button(text: String) = hasText(text) and hasRole(Role.Button)

  private fun tap(text: String) {
    compose.awaitNode(button(text))
    compose.onNode(button(text)).performScrollTo().performClick()
  }

  private fun tapKey(text: String) = compose.onNode(button(text)).performClick()

  private fun tab(text: String) = compose.onNode(hasText(text) and hasRole(Role.Tab)).performClick()

  private fun file(name: String, bytes: ByteArray) = File(folder.root, name).apply { writeBytes(bytes) }

  /** Answers the system file picker the app just opened with [file], as if the user had chosen it there. */
  private fun choose(action: String, file: File) {
    val activity = shadowOf(compose.activity)
    val asked = checkNotNull(activity.nextStartedActivityForResult) { "No file picker was opened" }.intent
    assertEquals(action, asked.action)
    compose.runOnUiThread { activity.receiveResult(asked, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file))) }
  }

  private fun pickBackup(bytes: ByteArray) {
    compose.awaitNode(isHeading("Choose your backup"))
    tapKey("Choose backup file")
    choose(Intent.ACTION_OPEN_DOCUMENT, file("plaintube-picked.json", bytes))
  }

  private fun review(bytes: ByteArray) {
    pickBackup(bytes)
    compose.awaitNode(isHeading("Review your backup"))
    compose.awaitNode(hasText("New") or hasText("Already here"))
  }

  private fun awaitRow(name: String, tag: String) = compose.awaitNode(hasText(name) and hasText(tag))

  private fun made(): Backup = runBlocking { graph.library.madeByUser() }

  private val sample = sampleBackup("v2.json")

  @Test
  fun theReviewShowsWhatARestoreDoesAndRestoringDoesIt() {
    launch(seed = { library.createFolder("Kitchen", now = 1) })
    tap("Restore a backup")
    review(sample)
    compose
      .onNode(hasText("Saved", substring = true) and hasText("Nothing on this phone is removed.", substring = true))
      .assertExists()
    compose.onNodeWithText("1 name is already here").assertExists()
    compose.onNode(hasText("Combine") and hasRole(Role.RadioButton)).assertIsSelected()
    compose.onNodeWithText("Older videos may show no title. They still play.").assertExists()
    awaitRow("Kitchen", "Adds 2")
    tab("Channels")
    awaitRow("Quiet Workshop", "Hidden")
    tab("Playlists")
    awaitRow("Weekend", "3 videos")
    assertEquals(1, made().folders.size)

    tapKey("Restore")
    compose.awaitNode(hasText("Restored 3 folders and 4 playlists"))
    compose.awaitNode(hasText("All folders"))
    assertEquals(listOf("Kitchen", "Code", "Code"), made().folders.map { it.name })
    assertEquals(listOf("Watch later", "Weekend", "Mix", "mix"), made().playlists.map { it.name })
    assertEquals(1, checks)
    assertNull(graph.restoreDraft.value)
  }

  @Test
  fun aFailedWriteSaysSoAndCanBeTriedAgain() {
    launch()
    tap("Restore a backup")
    review(sample)
    val before = made()
    graph.library.openHelper.writableDatabase.execSQL(
      "CREATE TRIGGER fails BEFORE INSERT ON playlist_video BEGIN SELECT RAISE(ABORT, 'disk full'); END",
    )
    tapKey("Restore")
    compose.awaitNode(hasText("Couldn't restore the backup. Nothing was changed."))
    compose.onNode(isHeading("Review your backup")).assertExists()
    assertEquals(before, made())

    graph.library.openHelper.writableDatabase.execSQL("DROP TRIGGER fails")
    compose.onNode(button("Restore")).assertIsEnabled()
    tapKey("Restore")
    compose.awaitNode(hasText("Restored 3 folders and 4 playlists"))
  }

  @Test
  fun aNewPhoneGoesFromWelcomeToHomeWithoutATakeoutImport() {
    launch(start = Welcome, settings = AppSettings())
    tapKey("Restore a backup")
    compose.awaitNode(isHeading("Before you start"))
    tapKey("Agree and continue")
    review(sample)
    assertFalse(graph.currentSettings().onboarded)
    tapKey("Restore")
    compose.awaitNode(hasText("Restored 3 folders and 4 playlists"))
    compose.awaitNode(hasText("Kitchen") and hasRole(Role.Tab))
    assertEquals(listOf("Kitchen", "Code", "Code"), made().folders.map { it.name })
    assertEquals(listOf("Quiet Workshop"), made().creators.filter { it.hidden }.map { it.name })
    assertTrue(graph.currentSettings().onboarded)
    assertEquals(CONSENT_VERSION, graph.currentSettings().consentVersion)
    assertEquals(1, checks)
  }

  @Test
  fun keepingBothShowsTheNewNameAndAddsItBesideTheOther() {
    launch(seed = { library.createFolder("kitchen", now = 1) })
    tap("Restore a backup")
    review(sample)
    awaitRow("Kitchen", "Adds 2")
    compose.onNode(hasText("Keep both") and hasRole(Role.RadioButton)).performClick()
    awaitRow("Kitchen", "New, as Kitchen (2)")
    tapKey("Restore")
    compose.awaitNode(hasText("Restored 3 folders and 4 playlists"))
    assertEquals(listOf("kitchen", "Kitchen (2)", "Code", "Code"), made().folders.map { it.name })
  }

  @Test
  fun withoutASharedNameThereIsNothingToChoose() {
    launch(seed = { library.createFolder("Something else", now = 1) })
    tap("Restore a backup")
    review(sample)
    compose.onNodeWithText("already here", substring = true, ignoreCase = true).assertDoesNotExist()
    compose.onNodeWithText("Keep both").assertDoesNotExist()
    compose.onNodeWithText("Not restored").assertDoesNotExist()
  }

  @Test
  fun backFromTheReviewWritesNothing() {
    launch()
    tap("Restore a backup")
    review(sample)
    compose.onNode(hasContentDescription("Back")).performClick()
    compose.awaitNode(isHeading("Choose your backup"))
    compose.onNode(hasContentDescription("Back")).performClick()
    compose.awaitNode(isHeading("Appearance"))
    assertEquals(Backup(exported = "", creators = emptyList(), folders = emptyList(), playlists = emptyList()), made())
  }

  @Test
  fun aFileThatCannotBeRestoredSaysWhyAndAnotherCanBeChosen() {
    launch()
    tap("Restore a backup")
    pickBackup(sample.copyOf(sample.size / 2))
    compose.awaitNode(hasText("This isn't a PlainTube backup, or the file is damaged."))
    pickBackup("""{"app":"plaintube","version":3,"shelves":[]}""".toByteArray())
    compose.awaitNode(hasText("This backup was made by a newer PlainTube. Update the app, then try again."))
    pickBackup(ByteArray(21 * 1024 * 1024) { ' '.code.toByte() })
    compose.awaitNode(hasText("This file is too large to be a PlainTube backup."))
    compose.onNodeWithText("newer PlainTube", substring = true).assertDoesNotExist()
    review(sample)
    compose.onNode(button("Restore")).assertIsEnabled()
  }

  @Test
  fun entriesThatCannotBeRestoredAreCounted() {
    launch()
    tap("Restore a backup")
    review(sample.decodeToString().replace("kitchen0001", "not a video").toByteArray())
    compose.onNodeWithText("Not restored").performScrollTo()
    compose.onNodeWithText("Entries PlainTube couldn't read").assertExists()
  }

  @Test
  fun backingUpSavesAFileThatTheRestorePagesRead() {
    launch(seed = { library.createFolder("Garden", now = 1) })
    tap("Back up folders and playlists")
    val saved = File(folder.root, "my own name.json")
    choose(Intent.ACTION_CREATE_DOCUMENT, saved)
    compose.awaitNode(hasText("Saved my own name.json"))
    assertEquals(listOf("Garden"), opened(saved.readBytes()).backup.folders.map { it.name })

    tap("Restore a backup")
    review(saved.readBytes())
    awaitRow("Garden", "Already here")
    compose.onNode(button("Nothing new to add")).assertIsNotEnabled()
  }

  @Test
  fun aRestoreInProgressCannotBeLeft() {
    launch()
    tap("Restore a backup")
    review(sample)
    val busy = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    other.launch {
      graph.library.withTransaction {
        busy.complete(Unit)
        release.await()
      }
    }
    runBlocking { busy.await() }
    tapKey("Restore")
    compose.onNode(button("Restore")).assertIsNotEnabled()
    compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    compose.onNode(hasContentDescription("Back")).performClick()
    compose.onNode(isHeading("Review your backup")).assertExists()
    release.complete(Unit)
    compose.awaitNode(hasText("Restored 3 folders and 4 playlists"))
    assertEquals(3, made().folders.size)
  }

  @Test
  fun aReviewWithoutItsFileAsksForItAgain() {
    launch(start = RestorePreview)
    compose.onNode(isHeading("Your backup is no longer open")).assertExists()
    compose.onNode(button("Choose the file again")).assertExists()
  }
}
