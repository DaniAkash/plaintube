package com.daniakash.plaintube.modules.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.room.withTransaction
import com.daniakash.plaintube.modules.db.NONE_DUE
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import kotlinx.coroutines.flow.first

/** YouTube data is refreshed or deleted within 30 days of fetching it. */
const val KEEP_YOUTUBE_DATA_MS = 30L * 24 * 60 * 60 * 1000

/**
 * How long the refreshes of short visits get to renew old details before a clean-up at the start of a visit stops
 * waiting for them, counted from the first visit that left before its clean-up.
 */
const val RENEW_FIRST_MS = 24L * 60 * 60 * 1000

private val cleanUpOwedSince = longPreferencesKey("clean_up_owed_since")

/** What one pass of [keepWithinThirtyDays] did. */
data class RetentionResult(val deleted: Int, val hidden: Int, val cachesCleared: Boolean)

/**
 * The start of a visit, before its refresh: deletes or hides what is already older than 30 days, so that visits too
 * short to finish a refresh cannot put it off. Details the coming refresh should renew are left for it, until a full
 * clean-up has been owed for [RENEW_FIRST_MS]; then nothing is left. When it was first owed is saved.
 */
suspend fun cleanUpOverdue(
  library: PlainTubeDatabase,
  settings: DataStore<Preferences>,
  stores: DeviceStores,
  now: Long,
): RetentionResult {
  val owedSince =
    settings.data.first()[cleanUpOwedSince] ?: now.also { settings.edit { prefs -> prefs[cleanUpOwedSince] = now } }
  val renewFirst = now - owedSince in 0 until RENEW_FIRST_MS
  return keepWithinThirtyDays(library, settings, stores, now, renewing = if (renewFirst) now else NONE_DUE)
}

/**
 * Runs once a visit's refresh has had its chance to renew video details, and from [cleanUpOverdue]. A video counts as
 * refreshed when it was written in the last 30 days, or when its creator's feed was read in that time and still lists
 * it. Videos not refreshed within 30 days are deleted, unless a playlist, folder, the queue or the history keeps them;
 * those keep their ID but lose their title, date and length until a refresh brings them back. Videos that the feeds of
 * channels due by [renewing] should renew are left alone. The thumbnail and feed caches are emptied at least every 30
 * days.
 */
suspend fun keepWithinThirtyDays(
  library: PlainTubeDatabase,
  settings: DataStore<Preferences>,
  stores: DeviceStores,
  now: Long,
  renewing: Long = NONE_DUE,
): RetentionResult {
  val cutoff = now - KEEP_YOUTUBE_DATA_MS
  val (deleted, hidden) =
    library.withTransaction {
      library.library().deleteStaleUnsaved(cutoff, renewing) to library.library().hideStaleSaved(cutoff, renewing)
    }
  val lastClear = settings.appSettings().first().lastCacheClearAt
  val clear = lastClear == null || lastClear < cutoff
  if (clear) {
    stores.clearHttpCache()
    stores.clearImages()
    settings.updateSettings { it.copy(lastCacheClearAt = now) }
  }
  if (renewing == NONE_DUE) settings.edit { it.remove(cleanUpOwedSince) }
  return RetentionResult(deleted, hidden, clear)
}
