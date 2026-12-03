package com.daniakash.plaintube.modules.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsTest {
  @get:Rule val folder = TemporaryFolder()

  private fun TestScope.store(file: File) = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }

  @Test
  fun freshInstallUsesTheDefaults() = runTest {
    assertEquals(AppSettings(), store(folder.newFile("a.preferences_pb")).appSettings().first())
  }

  @Test
  fun everySettingSurvivesARoundTrip() = runTest {
    val store = store(folder.newFile("b.preferences_pb"))
    val changed =
      AppSettings(
        onboarded = true,
        consentVersion = 2,
        openInYouTubeApp = true,
        themeMode = ThemeMode.Dark,
        useWallpaperColors = false,
        pictureInPicture = false,
        lastImportAt = 1_700_000_000_000,
        homeTab = "folder:7",
        handOverFromHere = true,
      )
    store.updateSettings { changed }
    assertEquals(changed, store.appSettings().first())

    store.updateSettings { it.copy(lastImportAt = null, themeMode = ThemeMode.Light) }
    val after = store.appSettings().first()
    assertEquals(null, after.lastImportAt)
    assertEquals(ThemeMode.Light, after.themeMode)
    assertEquals(2, after.consentVersion)
  }

  @Test
  fun pictureInPictureIsOnEvenWhereTheOldDefaultOffWasStored() = runTest {
    val store = store(folder.newFile("c.preferences_pb"))
    store.edit { it[booleanPreferencesKey("picture_in_picture")] = false }
    assertTrue(store.appSettings().first().pictureInPicture)

    store.updateSettings { it.copy(pictureInPicture = false) }
    assertEquals(false, store.appSettings().first().pictureInPicture)
    assertEquals(null, store.data.first()[booleanPreferencesKey("picture_in_picture")])
  }
}
