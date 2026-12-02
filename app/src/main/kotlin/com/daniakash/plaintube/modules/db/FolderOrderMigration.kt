package com.daniakash.plaintube.modules.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 2 to 3: folder positions become a dense 0, 1, 2 order that the user arranges. Older versions could give two
 * folders the same position after a delete, so ties keep the order they were shown in, oldest first.
 */
val RenumberFolderPositions =
  object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL(
        "UPDATE folder SET position = (SELECT COUNT(*) FROM folder f WHERE f.position < folder.position " +
          "OR (f.position = folder.position AND f.id < folder.id))",
      )
    }
  }

/** Every hand-written migration, for each place that opens the library. */
val LibraryMigrations = arrayOf(RenumberFolderPositions)
