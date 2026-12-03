package com.daniakash.plaintube.modules.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.readQueue
import com.daniakash.plaintube.modules.playback.writeQueue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QueueMigrationTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()

  private fun SQLiteDatabase.library() {
    (1..18).forEach { execSQL("INSERT INTO folder VALUES ($it, 'Folder $it', 'Sky', ${it - 1}, $it)") }
    (1..44).forEach { i ->
      execSQL(
        "INSERT INTO creator (id, name, url, color, addedAt, source, followed) " +
          "VALUES ('UC$i', 'Channel $i', '', 'Sky', $i, 'takeout', 1)",
      )
      execSQL("INSERT INTO folder_creator VALUES (${(i - 1) % 18 + 1}, 'UC$i')")
      execSQL(
        "INSERT INTO video (id, title, publishedAt, creatorId, isShort, fetchedAt) " +
          "VALUES ('video${i.toString().padStart(6, '0')}', 'Video $i', $i, 'UC$i', 0, $i)",
      )
    }
    execSQL("INSERT INTO folder_video VALUES (1, 'video000044')")
    execSQL("INSERT INTO playlist VALUES ('PL1', 'Mix', 'takeout', 0, 1, 0)")
    execSQL("INSERT INTO playlist_video VALUES ('PL1', 'video000002', 0), ('PL1', 'video000001', 1)")
    execSQL("INSERT INTO watch_history VALUES ('video000003', 30), ('video000004', 40)")
    execSQL("INSERT INTO playback_progress VALUES ('video000003', 125, 30)")
  }

  @Test
  fun everyShippedVersionKeepsItsWholeLibraryAndStartsWithoutAQueue() = runTest {
    (1..4).forEach { version ->
      val name = "queue-migration-from-$version.db"
      createFromSchema(context.getDatabasePath(name), version) { library() }
      val db =
        Room.databaseBuilder(context, PlainTubeDatabase::class.java, name)
          .addMigrations(*LibraryMigrations)
          .allowMainThreadQueries()
          .build()
      try {
        val from = "from version $version"
        assertEquals(from, 44, db.creators().all().size)
        assertEquals(from, (1..18).map { "Folder $it" }, db.library().folders().map { it.name })
        assertEquals(from, 44, db.library().folderCreators().size)
        assertEquals(from, listOf("video000044"), db.library().folderVideos().map { it.videoId })
        assertEquals(from, listOf("video000002", "video000001"), db.playlists().videoIds("PL1"))
        assertEquals(from, listOf("video000004", "video000003"), db.history().observe().first().map { it.videoId })
        assertEquals(from, 125, db.history().progress("video000003")?.positionSec)
        assertEquals(from, "Video 7", db.videos().get("video000007")?.title)
        assertEquals(from, listOf("video000007"), db.videos().search(ftsMatch("video 7")).map { it.id })
        assertNull(from, db.readQueue())

        val queue = PlayQueue(listOf("video000002", "video000009"), index = 1)
        db.writeQueue(queue, before = null)
        assertEquals(from, queue, db.readQueue())
      } finally {
        db.close()
      }
    }
  }
}
