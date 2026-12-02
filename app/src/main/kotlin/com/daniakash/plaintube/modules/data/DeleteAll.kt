package com.daniakash.plaintube.modules.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Deletes everything PlainTube stored on this phone: the library, the settings, the feed and thumbnail caches, and the
 * player's cookies, web storage and cache. Nothing stored by YouTube changes.
 */
suspend fun deleteAllData(
  library: PlainTubeDatabase,
  settings: DataStore<Preferences>,
  stores: DeviceStores,
  host: Context,
) {
  withContext(Dispatchers.IO) {
    library.clearAllTables()
    // Cleared pages can linger in the write-ahead log until it is reused; truncating it removes them now.
    library.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
  }
  settings.edit { it.clear() }
  stores.clearHttpCache()
  stores.clearImages()
  stores.clearWeb(host)
}
