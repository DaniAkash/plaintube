package com.daniakash.plaintube.modules.db

import androidx.room.withTransaction
import com.daniakash.plaintube.ui.theme.FolderColor

/** Folder colours cycle through the seven, so a new folder never matches the one before it. */
fun nextFolderColor(existing: Int): FolderColor = FolderColor.entries[existing % FolderColor.entries.size]

/** Adds a folder at the end of the list and returns its ID. */
suspend fun PlainTubeDatabase.createFolder(name: String, color: FolderColor? = null, now: Long): Long =
  withTransaction {
    val count = folders().count()
    folders()
      .insert(
        FolderEntity(
          name = name.trim(),
          color = (color ?: nextFolderColor(count)).name,
          position = count,
          createdAt = now,
        ),
      )
  }
