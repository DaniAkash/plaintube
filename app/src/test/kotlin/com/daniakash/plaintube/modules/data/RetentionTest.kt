package com.daniakash.plaintube.modules.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.WatchHistoryEntity
import com.daniakash.plaintube.modules.db.toggleWatchLater
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RetentionTest {
  @get:Rule val folder = TemporaryFolder()

  private val db by lazy {
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PlainTubeDatabase::class.java)
      .allowMainThreadQueries()
      .build()
  }
  private val cleared = mutableListOf<String>()
  private val stores =
    DeviceStores(clearHttpCache = { cleared += "http" }, clearImages = { cleared += "images" }, clearWeb = {})
  private val day = 24L * 60 * 60 * 1000
  private val now = 100 * day

  @After fun close() = db.close()

  private fun settings() =
    PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) {
      File(folder.root, "settings.preferences_pb")
    }

  private fun video(id: String, fetchedDaysAgo: Long) =
    VideoEntity(
      id,
      "Title $id",
      publishedAt = 5,
      durationSec = 60,
      creatorId = "UCa",
      fetchedAt = now - fetchedDaysAgo * day,
    )

  @Test
  fun dataOlderThanThirtyDaysIsDeletedOrHiddenWhenSaved() = runTest {
    db.videos().upsert(listOf(video("fresh000001", 3), video("stale000001", 31), video("saved000001", 40)))
    db.toggleWatchLater("saved000001")
    db.history().record(listOf(WatchHistoryEntity("fresh000001", 1)))

    val result = keepWithinThirtyDays(db, settings(), stores, now)

    assertEquals(1 to 1, result.deleted to result.hidden)
    assertNull(db.videos().get("stale000001"))
    val saved = db.videos().get("saved000001")!!
    assertEquals(Triple("", null, null), Triple(saved.title, saved.publishedAt, saved.durationSec))
    assertEquals("Title fresh000001", db.videos().get("fresh000001")!!.title)
  }

  @Test
  fun cachesAreEmptiedAtLeastEveryThirtyDays() = runTest {
    val store = settings()
    assertEquals(true, keepWithinThirtyDays(db, store, stores, now).cachesCleared)
    assertEquals(listOf("http", "images"), cleared)
    assertEquals(now, store.appSettings().first().lastCacheClearAt)

    assertEquals(false, keepWithinThirtyDays(db, store, stores, now + 29 * day).cachesCleared)
    store.updateSettings { it.copy(lastCacheClearAt = now - 31 * day) }
    assertEquals(true, keepWithinThirtyDays(db, store, stores, now).cachesCleared)
  }
}
