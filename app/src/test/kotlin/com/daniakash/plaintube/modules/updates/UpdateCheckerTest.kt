package com.daniakash.plaintube.modules.updates

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.daniakash.plaintube.testing.TestInstalled
import com.daniakash.plaintube.testing.testUpdate
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val HOUR = 60L * 60 * 1000
private const val DAY = 24 * HOUR
private const val WAITS = 500
private const val WAIT_MS = 10L

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateCheckerTest {
  @get:Rule val folder = TemporaryFolder()

  private var now = 1_000 * DAY
  private var requests = 0
  private var answer: suspend () -> UpdateFetch = { UpdateFetch.Latest(testUpdate()) }
  private val source = UpdateSource {
    requests++
    answer()
  }

  private fun TestScope.store() =
    PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("settings.preferences_pb") }

  private fun TestScope.checker(
    store: DataStore<Preferences> = store(),
    installed: InstalledApp = TestInstalled,
  ): UpdateChecker = updateChecker(backgroundScope, store, source, installed, now = { now }).also { runCurrent() }

  private fun TestScope.run(action: () -> Unit) {
    action()
    runCurrent()
  }

  /** Lets a check that really reaches a server on another thread come to its end. */
  private fun TestScope.awaitCheck(checker: UpdateChecker) {
    runCurrent()
    repeat(WAITS) {
      if (checker.now().progress != UpdateProgress.Checking) return
      Thread.sleep(WAIT_MS)
      runCurrent()
    }
  }

  private fun UpdateChecker.now() = checkNotNull(status.value)

  @Test
  fun checksOnceADayHoweverOftenTheAppIsOpened() = runTest {
    val checker = checker()
    run(checker.checkIfDue)
    assertEquals(testUpdate(), checker.now().offer?.update)

    now += DAY - 1
    repeat(3) { run(checker.checkIfDue) }
    assertEquals(1, requests)

    now += 1
    run(checker.checkIfDue)
    assertEquals(2, requests)
  }

  @Test
  fun anyAnswerIsTheCheckOfTheDayEvenAnErrorOrABrokenFile() = runTest {
    MockWebServer().use { server ->
      server.start()
      val github = gitHubUpdateSource(lazy { updateHttpClient(OkHttpClient()) }, server.url("/"))
      answer = { github.latest() }
      val checker = checker()
      listOf(
          MockResponse.Builder().code(404).build(),
          MockResponse.Builder().code(500).build(),
          MockResponse.Builder().body("{").build(),
        )
        .forEachIndexed { day, response ->
          server.enqueue(response)
          checker.checkIfDue()
          awaitCheck(checker)
          assertEquals("for $response", day + 1, server.requestCount)
          assertNull(checker.now().state.checkedAt)

          now += DAY - 1
          checker.checkIfDue()
          awaitCheck(checker)
          assertEquals("within a day of $response", day + 1, server.requestCount)
          now += 1
        }
      server.enqueue(MockResponse.Builder().body(encodeManifest(testUpdate())).build())
      checker.checkIfDue()
      awaitCheck(checker)
      assertEquals(4, server.requestCount)
      assertEquals(now, checker.now().state.checkedAt)
    }
  }

  @Test
  fun aCheckWithoutAnAnswerIsSilentAndTriedAgainAfterAnHour() = runTest {
    answer = { UpdateFetch.NoAnswer("Offline") }
    val checker = checker()
    run(checker.checkIfDue)
    assertEquals(UpdateProgress.Idle, checker.now().progress)

    now += HOUR - 1
    run(checker.checkIfDue)
    assertEquals(1, requests)

    now += 1
    run(checker.checkIfDue)
    assertEquals(2, requests)
  }

  @Test
  fun noReleaseKeepsASavedOffer() = runTest {
    val checker = checker()
    run(checker.checkIfDue)
    answer = { UpdateFetch.NoRelease }
    run(checker.checkNow)
    assertEquals(UpdateProgress.Idle, checker.now().progress)
    assertEquals(testUpdate(), checker.now().offer?.update)
  }

  @Test
  fun aFailureKeepsTheUpdateAlreadyKnown() = runTest {
    val checker = checker()
    run(checker.checkIfDue)
    answer = { UpdateFetch.Unusable("HTTP 500") }
    run(checker.checkNow)
    assertEquals(UpdateProgress.Failed, checker.now().progress)
    assertEquals(testUpdate(), checker.now().offer?.update)
  }

  @Test
  fun nothingIsAskedWhileTheSwitchIsOffExceptByHand() = runTest {
    val checker = checker()
    run { checker.setAutoCheck(false) }
    repeat(3) {
      now += 2 * DAY
      run(checker.checkIfDue)
    }
    assertEquals(0, requests)

    run(checker.checkNow)
    assertEquals(1, requests)
    assertEquals(testUpdate(), checker.now().offer?.update)
    assertFalse(checker.now().state.autoCheck)
  }

  @Test
  fun checkNowAsksEvenRightAfterACheck() = runTest {
    val checker = checker()
    run(checker.checkIfDue)
    run(checker.checkNow)
    assertEquals(2, requests)
  }

  @Test
  fun checkNowIsNotLostWhileAnAutomaticCheckIsStarting() = runTest {
    val checker = checker()
    run { checker.setAutoCheck(false) }
    run {
      checker.checkIfDue()
      checker.checkNow()
    }
    assertEquals(1, requests)
    assertEquals(testUpdate(), checker.now().offer?.update)
  }

  @Test
  fun aCheckThatNeverGetsAnAnswerFailsAfterTwentySeconds() = runTest {
    answer = { CompletableDeferred<UpdateFetch>().await() }
    val checker = checker()
    run(checker.checkNow)
    advanceTimeBy(20.seconds)
    assertEquals(UpdateProgress.Checking, checker.now().progress)
    runCurrent()
    assertEquals(UpdateProgress.Failed, checker.now().progress)
  }

  @Test
  fun leavingTheAppEndsTheCheckAndItCountsAsATry() = runTest {
    answer = { CompletableDeferred<UpdateFetch>().await() }
    val checker = checker()
    run(checker.checkIfDue)
    assertEquals(UpdateProgress.Checking, checker.now().progress)

    run(checker.stop)
    assertEquals(UpdateProgress.Idle, checker.now().progress)
    run(checker.checkIfDue)
    assertEquals(1, requests)
  }

  @Test
  fun laterAndSkipAreRemembered() = runTest {
    val store = store()
    val checker = checker(store)
    run(checker.checkIfDue)
    run(checker.skip)
    assertEquals(false, checker.now().offer?.announced)

    run(checker.later)
    assertEquals(true, checker.now().offer?.announced)
    assertEquals(now, checker(store).now().state.laterAt)
  }

  @Test
  fun theOfferIsGoneOnceTheUpdateIsInstalled() = runTest {
    val store = store()
    val before = checker(store)
    run(before.checkIfDue)
    run(before.later)

    val after = checker(store, TestInstalled.copy(versionCode = 2, versionName = "0.2.0"))
    assertNull(after.now().offer)
    run(after.checkIfDue)
    assertEquals(1, requests)
    assertNull(after.now().state.latest)
    assertNull(after.now().state.laterAt)
  }
}
