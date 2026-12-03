package com.daniakash.plaintube.modules.updates

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.testing.testUpdate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateStoreTest {
  @get:Rule val folder = TemporaryFolder()

  private val saved =
    UpdateState(
      autoCheck = false,
      triedAt = 7,
      answeredAt = 5,
      checkedAt = 4,
      noRelease = true,
      latest = testUpdate(),
      laterAt = 6,
      skipped = 2,
    )

  private fun TestScope.store() =
    PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("settings.preferences_pb") }

  @Test
  fun everythingSurvivesARoundTrip() = runTest {
    val store = store()
    assertEquals(UpdateState(), store.updateState().first())
    store.changeUpdateState { saved }
    assertEquals(saved, store.updateState().first())
    store.changeUpdateState { UpdateState() }
    assertEquals(UpdateState(), store.updateState().first())
  }

  @Test
  fun settingsAndUpdatesLeaveEachOtherAlone() = runTest {
    val store = store()
    store.changeUpdateState { saved }
    store.updateSettings { it.copy(openInYouTubeApp = true) }
    assertEquals(saved, store.updateState().first())
    store.changeUpdateState { it.copy(laterAt = null) }
    assertTrue(store.appSettings().first().openInYouTubeApp)
  }

  @Test
  fun anUnreadableSavedReleaseIsForgotten() = runTest {
    val store = store()
    store.changeUpdateState { saved }
    store.edit { it[stringPreferencesKey("update_latest")] = "{" }
    assertNull(store.updateState().first().latest)
  }
}
