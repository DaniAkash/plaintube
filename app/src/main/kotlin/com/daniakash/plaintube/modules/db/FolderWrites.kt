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
          position = folderOrder().nextPosition(),
          createdAt = now,
        ),
      )
  }

/**
 * Puts the folders in the order of [ids], which the Folders tab and Home's tabs both follow. Folders missing from
 * [ids], such as one made meanwhile, keep their order after them.
 */
suspend fun PlainTubeDatabase.reorderFolders(ids: List<Long>) = withTransaction {
  val known = folderOrder().orderedIds()
  val order = ids.filter { it in known } + known.filterNot { it in ids }
  order.forEachIndexed { position, id -> folderOrder().setPosition(id, position) }
}
