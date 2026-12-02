package com.daniakash.plaintube.modules.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FolderOrderMigrationTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val name = "folder-order-migration-test.db"

  private fun SQLiteDatabase.folder(id: Long, name: String, position: Int) =
    insertOrThrow(
      "folder",
      null,
      ContentValues().apply {
        put("id", id)
        put("name", name)
        put("color", "Sky")
        put("position", position)
        put("createdAt", id)
      },
    )

  private fun open() =
    Room.databaseBuilder(context, PlainTubeDatabase::class.java, name)
      .addMigrations(*LibraryMigrations)
      .allowMainThreadQueries()
      .build()

  @Test
  fun upgradingKeepsTheShownOrderAndNumbersItFromZero() = runTest {
    // A delete in an older version could leave two folders at the same position.
    createFromSchema(context.getDatabasePath(name), version = 2) {
      folder(1, "Curiosity", position = 0)
      folder(4, "Kitchen", position = 2)
      folder(2, "Code", position = 2)
      folder(3, "Wind down", position = 7)
    }
    val db = open()
    try {
      val summaries = db.folders().observeSummaries().first()
      assertEquals(listOf("Curiosity", "Code", "Kitchen", "Wind down"), summaries.map { it.folder.name })
      assertEquals(listOf(0, 1, 2, 3), summaries.map { it.folder.position })

      db.reorderFolders(listOf(3L, 1L))
      assertEquals(
        listOf("Wind down", "Curiosity", "Code", "Kitchen"),
        db.folders().observeSummaries().first().map { it.folder.name },
      )
      val id = db.createFolder("Film and essays", now = 9)
      assertEquals(id, db.folderOrder().orderedIds().last())
    } finally {
      db.close()
    }
  }
}
