package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Single videos kept in a folder although their creator lives elsewhere. */
@Dao
interface PinDao {
  @Query("SELECT folderId FROM folder_video WHERE videoId = :videoId")
  fun observeFolderIds(videoId: String): Flow<List<Long>>

  /** The folders that show [videoId]: those its channel is in and those it was saved to. */
  @Query(
    "SELECT folderId FROM folder_creator WHERE creatorId = :creatorId " +
      "UNION SELECT folderId FROM folder_video WHERE videoId = :videoId",
  )
  fun observeFoldersHolding(videoId: String, creatorId: String?): Flow<List<Long>>

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun pin(link: FolderVideoEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun pinAll(links: List<FolderVideoEntity>)

  @Query("DELETE FROM folder_video WHERE folderId = :folderId AND videoId = :videoId")
  suspend fun unpin(folderId: Long, videoId: String)
}
