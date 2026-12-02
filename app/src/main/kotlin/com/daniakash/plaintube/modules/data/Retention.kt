package com.daniakash.plaintube.modules.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room.withTransaction
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import kotlinx.coroutines.flow.first

/** YouTube data is refreshed or deleted within 30 days of fetching it. */
const val KEEP_YOUTUBE_DATA_MS = 30L * 24 * 60 * 60 * 1000

/** What one pass of [keepWithinThirtyDays] did. */
data class RetentionResult(val deleted: Int, val hidden: Int, val cachesCleared: Boolean)

/**
 * Runs when the app opens, after the feed refresh has had its chance to renew video details. A video counts as
 * refreshed when it was written in the last 30 days, or when its creator's feed was read in that time and still lists
 * it. Videos not refreshed within 30 days are deleted, unless a playlist, folder or the history keeps them; those keep
 * their ID but lose their title, date and length until a refresh brings them back. The thumbnail and feed caches are
 * emptied at least every 30 days.
 */
suspend fun keepWithinThirtyDays(
  library: PlainTubeDatabase,
  settings: DataStore<Preferences>,
  stores: DeviceStores,
  now: Long,
): RetentionResult {
  val cutoff = now - KEEP_YOUTUBE_DATA_MS
  val (deleted, hidden) =
    library.withTransaction { library.library().deleteStaleUnsaved(cutoff) to library.library().hideStaleSaved(cutoff) }
  val lastClear = settings.appSettings().first().lastCacheClearAt
  val clear = lastClear == null || lastClear < cutoff
  if (clear) {
    stores.clearHttpCache()
    stores.clearImages()
    settings.updateSettings { it.copy(lastCacheClearAt = now) }
  }
  return RetentionResult(deleted, hidden, clear)
}
