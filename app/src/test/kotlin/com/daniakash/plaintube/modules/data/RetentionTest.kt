package com.daniakash.plaintube.modules.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.ChannelCheckEntity
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.modules.db.WatchHistoryEntity
import com.daniakash.plaintube.modules.db.toggleWatchLater
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.readQueue
import com.daniakash.plaintube.modules.playback.writeQueue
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
  fun queuedVideosKeepTheirPlaceLikePlaylistVideos() = runTest {
    db.videos().upsert(listOf(video("queued00001", 40), video("stale000001", 40)))
    db.writeQueue(PlayQueue(listOf("queued00001", "queued00002")), before = null)

    val result = keepWithinThirtyDays(db, settings(), stores, now)

    assertEquals(1 to 1, result.deleted to result.hidden)
    assertEquals("", db.videos().get("queued00001")!!.title)
    assertEquals(listOf("queued00001", "queued00002"), db.readQueue()!!.ids)
  }

  @Test
  fun videosTheirCreatorsFeedStillListsCountAsRefreshed() = runTest {
    db.creators().upsert(listOf(CreatorEntity("UCa", "A", "https://www.youtube.com/channel/UCa", "Sky", 1, "takeout")))
    db.channelChecks().upsert(listOf(ChannelCheckEntity("UCa", lastSuccessAt = now - 2 * day, nextDueAt = now)))
    // Sixteen uploads written 40 days ago; the feed lists the newest fifteen.
    db
      .videos()
      .upsert((1..16).map { video("listed${it.toString().padStart(5, '0')}", 40).copy(publishedAt = it.toLong()) })

    val store = settings()
    val result = keepWithinThirtyDays(db, store, stores, now)

    assertEquals(1 to 0, result.deleted to result.hidden)
    assertNull(db.videos().get("listed00001"))
    assertEquals("Title listed00002", db.videos().get("listed00002")!!.title)

    db.channelChecks().upsert(listOf(ChannelCheckEntity("UCa", lastSuccessAt = now - 31 * day, nextDueAt = now)))
    assertEquals(15, keepWithinThirtyDays(db, store, stores, now).deleted)
  }

  @Test
  fun anOverdueCleanUpLeavesWhatTheNextRefreshShouldRenewForADayOnly() = runTest {
    val channel = { id: String, hidden: Boolean ->
      CreatorEntity(id, id, "https://www.youtube.com/channel/$id", "Sky", 1, "takeout", hidden = hidden)
    }
    db.creators().upsert(listOf(channel("UCa", false), channel("UClater", false), channel("UChidden", true)))
    val stale = now - 31 * day
    db
      .channelChecks()
      .upsert(
        listOf(
          ChannelCheckEntity("UCa", lastSuccessAt = stale, nextDueAt = now - day),
          ChannelCheckEntity("UClater", lastSuccessAt = stale, nextDueAt = now + day / 2),
          ChannelCheckEntity("UChidden", lastSuccessAt = stale, nextDueAt = now - day),
        ),
      )
    db
      .videos()
      .upsert((1..16).map { video("due${it.toString().padStart(8, '0')}", 31).copy(publishedAt = it.toLong()) })
    db
      .videos()
      .upsert(
        listOf(
          video("later000001", 31).copy(creatorId = "UClater"),
          video("hidden00001", 31).copy(creatorId = "UChidden"),
          video("saved000001", 31).copy(creatorId = "UChidden"),
        ),
      )
    db.toggleWatchLater("saved000001")
    val store = settings()

    val first = cleanUpOverdue(db, store, stores, now)

    assertEquals("the oldest is past what the feed lists", 3 to 1, first.deleted to first.hidden)
    assertEquals("Title due00000002", db.videos().get("due00000002")!!.title)
    assertEquals(0, cleanUpOverdue(db, store, stores, now + day / 4).deleted)
    assertEquals(15, cleanUpOverdue(db, store, stores, now + day).deleted)
  }

  @Test
  fun aFinishedCleanUpGivesTheNextVisitsADayAgain() = runTest {
    db.creators().upsert(listOf(CreatorEntity("UCa", "A", "https://www.youtube.com/channel/UCa", "Sky", 1, "takeout")))
    val store = settings()
    cleanUpOverdue(db, store, stores, now)
    keepWithinThirtyDays(db, store, stores, now)
    db.videos().upsert(listOf(video("stale000001", 31)))

    assertEquals(0, cleanUpOverdue(db, store, stores, now + 2 * day).deleted)
    assertEquals(1, cleanUpOverdue(db, store, stores, now + 3 * day).deleted)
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
