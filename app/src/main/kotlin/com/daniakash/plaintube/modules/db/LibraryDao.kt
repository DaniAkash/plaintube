package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A folder a creator is filed in, by name. */
data class CreatorFolder(val creatorId: String, val folderName: String)

/** Reads that span the whole library: the Library tab's counts and who is filed where. */
@Dao
interface LibraryDao {
  @Query(
    "SELECT fc.creatorId AS creatorId, f.name AS folderName FROM folder_creator fc " +
      "JOIN folder f ON f.id = fc.folderId ORDER BY f.position, f.id",
  )
  fun observeCreatorFolders(): Flow<List<CreatorFolder>>

  @Query("SELECT COUNT(*) FROM watch_history") fun observeHistoryCount(): Flow<Int>
}
