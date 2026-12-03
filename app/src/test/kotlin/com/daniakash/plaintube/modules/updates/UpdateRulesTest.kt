package com.daniakash.plaintube.modules.updates

import com.daniakash.plaintube.testing.TestInstalled
import com.daniakash.plaintube.testing.testUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 60L * 60 * 1000
private const val DAY = 24 * HOUR
private const val NOW = 1_000 * DAY

class UpdateRulesTest {
  private fun offer(state: UpdateState) = offerFor(state, TestInstalled)

  private fun card(state: UpdateState, now: Long = NOW) = cardFor(state, TestInstalled, now)

  @Test
  fun aNewerReleaseIsOffered() {
    val state = UpdateState(latest = testUpdate())
    assertEquals(UpdateOffer(testUpdate(), fits = true, skipped = false), offer(state))
    assertEquals(testUpdate(), card(state))
  }

  @Test
  fun theInstalledReleaseAndOlderOnesAreNot() {
    assertNull(offer(UpdateState()))
    assertNull(offer(UpdateState(latest = testUpdate(versionCode = 1, versionName = "0.1.0"))))
    assertNull(cardFor(UpdateState(latest = testUpdate(versionCode = 2)), TestInstalled.copy(versionCode = 3), NOW))
  }

  @Test
  fun aReleaseForNewerAndroidIsNotAnnounced() {
    val state = UpdateState(latest = testUpdate(minSdk = TestInstalled.sdk + 1))
    assertFalse(checkNotNull(offer(state)).fits)
    assertFalse(checkNotNull(offer(state)).announced)
    assertNull(card(state))
    assertTrue(checkNotNull(offer(UpdateState(latest = testUpdate(minSdk = TestInstalled.sdk)))).fits)
  }

  @Test
  fun laterHidesTheCardForAWeekAndNothingElse() {
    val state = UpdateState(latest = testUpdate(), laterAt = NOW)
    assertNull(card(state, NOW))
    assertNull(card(state, NOW + 7 * DAY - 1))
    assertEquals(testUpdate(), card(state, NOW + 7 * DAY))
    assertTrue(checkNotNull(offer(state)).announced)
  }

  @Test
  fun laterHidesAnImportantUpdateForADay() {
    val important = testUpdate(important = true)
    val state = UpdateState(latest = important, laterAt = NOW)
    assertNull(card(state, NOW + DAY - 1))
    assertEquals(important, card(state, NOW + DAY))
  }

  @Test
  fun aSkippedReleaseIsHiddenUntilANewerOne() {
    val skipped = UpdateState(latest = testUpdate(), skipped = 2)
    assertNull(card(skipped))
    assertFalse(checkNotNull(offer(skipped)).announced)

    val newer = skipped.copy(latest = testUpdate(versionCode = 3, versionName = "0.3.0"))
    assertEquals("0.3.0", card(newer)?.versionName)
  }

  @Test
  fun onceInstalledTheSavedReleaseAndItsChoicesAreDropped() {
    val state = UpdateState(checkedAt = 5, latest = testUpdate(), laterAt = 6, skipped = 2)
    assertEquals(state, state.withoutInstalled(TestInstalled))
    assertEquals(UpdateState(checkedAt = 5), state.withoutInstalled(TestInstalled.copy(versionCode = 2)))
  }

  @Test
  fun aCheckIsDueOnceADay() {
    assertTrue(isCheckDue(UpdateState(), NOW))
    assertFalse(isCheckDue(UpdateState(triedAt = NOW, answeredAt = NOW), NOW + DAY - 1))
    assertTrue(isCheckDue(UpdateState(triedAt = NOW, answeredAt = NOW), NOW + DAY))
  }

  @Test
  fun withoutAnAnswerTheNextTryIsAnHourAwayAtLeast() {
    val failed = UpdateState(triedAt = NOW, answeredAt = NOW - 2 * DAY)
    assertFalse(isCheckDue(failed, NOW + HOUR - 1))
    assertTrue(isCheckDue(failed, NOW + HOUR))
  }

  @Test
  fun savedTimesInTheFutureCountAsDue() {
    assertTrue(isCheckDue(UpdateState(triedAt = NOW + 1, answeredAt = NOW + 400 * DAY), NOW))
    assertEquals(testUpdate(), card(UpdateState(latest = testUpdate(), laterAt = NOW + DAY)))
  }

  @Test
  fun nothingIsDueWhileTheSwitchIsOff() {
    assertFalse(isCheckDue(UpdateState(autoCheck = false), NOW))
    assertFalse(isCheckDue(UpdateState(autoCheck = false, triedAt = NOW + DAY, answeredAt = NOW + DAY), NOW))
  }
}
