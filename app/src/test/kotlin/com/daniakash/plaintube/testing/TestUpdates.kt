package com.daniakash.plaintube.testing

import androidx.compose.ui.test.junit4.ComposeTestRule
import com.daniakash.plaintube.app.AppGraph
import com.daniakash.plaintube.modules.updates.InstalledApp
import com.daniakash.plaintube.modules.updates.UpdateApk
import com.daniakash.plaintube.modules.updates.UpdateFetch
import com.daniakash.plaintube.modules.updates.UpdateManifest
import com.daniakash.plaintube.modules.updates.UpdateSource
import com.daniakash.plaintube.modules.updates.UpdateState
import com.daniakash.plaintube.modules.updates.changeUpdateState
import com.daniakash.plaintube.modules.updates.updateChecker
import com.daniakash.plaintube.modules.updates.updateState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The phone and the PlainTube that tests run on. */
val TestInstalled = InstalledApp(versionCode = 1, versionName = "0.1.0", sdk = 36)

/** A release newer than [TestInstalled], as its `update.json` describes it. */
fun testUpdate(versionCode: Long = 2, versionName: String = "0.2.0", minSdk: Int = 26, important: Boolean = false) =
  UpdateManifest(
    schema = 1,
    versionCode = versionCode,
    versionName = versionName,
    minSdk = minSdk,
    published = "2027-01-12",
    important = important,
    notes = listOf("Folders can be shared as a file", "Faster start on older phones"),
    apk = UpdateApk(4_300_000),
  )

/**
 * This graph with the app's real checker, which runs in [scope] until the test cancels it, remembers [known] from
 * earlier and is answered by [source].
 */
fun AppGraph.withUpdates(
  scope: CoroutineScope,
  known: UpdateState,
  source: UpdateSource = UpdateSource { UpdateFetch.NoAnswer("No source") },
): AppGraph {
  runBlocking { settings.changeUpdateState { known } }
  return copy(updates = updateChecker(scope, settings, source, TestInstalled))
}

/** Waits until what is saved about updates is what [expected] accepts. */
fun ComposeTestRule.awaitUpdates(graph: AppGraph, expected: (UpdateState) -> Boolean) =
  waitUntil(timeoutMillis = 5_000) {
    waitForIdle()
    expected(graph.currentUpdates())
  }

fun AppGraph.currentUpdates(): UpdateState = runBlocking { settings.updateState().first() }
