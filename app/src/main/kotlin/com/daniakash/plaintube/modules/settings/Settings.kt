package com.daniakash.plaintube.modules.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class ThemeMode {
  System,
  Light,
  Dark,
}

/** Everything PlainTube remembers that is not library data. */
data class AppSettings(
  val onboarded: Boolean = false,
  val consentVersion: Int = 0,
  val openInYouTubeApp: Boolean = false,
  val themeMode: ThemeMode = ThemeMode.System,
  val useWallpaperColors: Boolean = true,
  val pictureInPicture: Boolean = true,
  val lastImportAt: Long? = null,
  val lastCacheClearAt: Long? = null,
  val homeTab: String? = null,
  val handOverFromHere: Boolean = false,
)

private object Keys {
  val onboarded = booleanPreferencesKey("onboarded")
  val consentVersion = intPreferencesKey("consent_version")
  val openInYouTubeApp = booleanPreferencesKey("open_in_youtube_app")
  val themeMode = stringPreferencesKey("theme_mode")
  val useWallpaperColors = booleanPreferencesKey("use_wallpaper_colors")
  // Picture-in-picture moved to a new key when it became on by default, so an old stored "off" does not carry over.
  val pictureInPicture = booleanPreferencesKey("pip_on_leave")
  val retiredPictureInPicture = booleanPreferencesKey("picture_in_picture")
  val lastImportAt = longPreferencesKey("last_import_at")
  // Feeds now keep a check time per creator; the old single timestamp is removed on the next write.
  val retiredFeedRefreshAt = longPreferencesKey("last_feed_refresh_at")
  val lastCacheClearAt = longPreferencesKey("last_cache_clear_at")
  val homeTab = stringPreferencesKey("home_tab")
  val handOverFromHere = booleanPreferencesKey("hand_over_from_here")
}

val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

fun Preferences.toAppSettings(): AppSettings {
  val defaults = AppSettings()
  return AppSettings(
    onboarded = this[Keys.onboarded] ?: defaults.onboarded,
    consentVersion = this[Keys.consentVersion] ?: defaults.consentVersion,
    openInYouTubeApp = this[Keys.openInYouTubeApp] ?: defaults.openInYouTubeApp,
    themeMode =
      this[Keys.themeMode]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: defaults.themeMode,
    useWallpaperColors = this[Keys.useWallpaperColors] ?: defaults.useWallpaperColors,
    pictureInPicture = this[Keys.pictureInPicture] ?: defaults.pictureInPicture,
    lastImportAt = this[Keys.lastImportAt],
    lastCacheClearAt = this[Keys.lastCacheClearAt],
    homeTab = this[Keys.homeTab],
    handOverFromHere = this[Keys.handOverFromHere] ?: defaults.handOverFromHere,
  )
}

/** The settings, emitted only when one of them changes, not when other keys in the same store do. */
fun DataStore<Preferences>.appSettings(): Flow<AppSettings> = data.map { it.toAppSettings() }.distinctUntilChanged()

/** Writes every field of [transform]'s result in one edit. */
suspend fun DataStore<Preferences>.updateSettings(transform: (AppSettings) -> AppSettings) {
  edit { prefs ->
    val next = transform(prefs.toAppSettings())
    prefs[Keys.onboarded] = next.onboarded
    prefs[Keys.consentVersion] = next.consentVersion
    prefs[Keys.openInYouTubeApp] = next.openInYouTubeApp
    prefs[Keys.themeMode] = next.themeMode.name
    prefs[Keys.useWallpaperColors] = next.useWallpaperColors
    prefs[Keys.pictureInPicture] = next.pictureInPicture
    next.lastImportAt?.let { prefs[Keys.lastImportAt] = it } ?: prefs.remove(Keys.lastImportAt)
    prefs.remove(Keys.retiredFeedRefreshAt)
    prefs.remove(Keys.retiredPictureInPicture)
    next.lastCacheClearAt?.let { prefs[Keys.lastCacheClearAt] = it } ?: prefs.remove(Keys.lastCacheClearAt)
    prefs[Keys.handOverFromHere] = next.handOverFromHere
    next.homeTab?.let { prefs[Keys.homeTab] = it } ?: prefs.remove(Keys.homeTab)
  }
}
