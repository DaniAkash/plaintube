package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CreatorDao {
  @Upsert suspend fun upsert(creators: List<CreatorEntity>)

  @Query("SELECT * FROM creator WHERE id = :id") suspend fun get(id: String): CreatorEntity?

  @Query("SELECT * FROM creator") suspend fun all(): List<CreatorEntity>

  @Query("SELECT * FROM creator WHERE id = :id") fun observe(id: String): Flow<CreatorEntity?>

  @Query("SELECT folderId FROM folder_creator WHERE creatorId = :id") fun observeFolderIds(id: String): Flow<List<Long>>

  @Query("SELECT * FROM creator WHERE followed = 1 AND hidden = 0 ORDER BY name COLLATE NOCASE")
  fun observeFollowed(): Flow<List<CreatorEntity>>

  @Query(
    "SELECT * FROM creator WHERE followed = 1 AND hidden = 0 AND id NOT IN (SELECT creatorId FROM folder_creator) " +
      "ORDER BY name COLLATE NOCASE",
  )
  fun observeUnsorted(): Flow<List<CreatorEntity>>

  @Query("SELECT COUNT(*) FROM creator WHERE followed = 1 AND hidden = 0") fun observeFollowedCount(): Flow<Int>

  @Query(
    "SELECT COUNT(*) FROM creator WHERE followed = 1 AND hidden = 0 " +
      "AND id NOT IN (SELECT creatorId FROM folder_creator)",
  )
  fun observeUnsortedCount(): Flow<Int>

  @Query("SELECT * FROM creator WHERE hidden = 0 AND name LIKE '%' || :text || '%' ORDER BY name COLLATE NOCASE")
  suspend fun findByName(text: String): List<CreatorEntity>

  @Query("DELETE FROM creator WHERE id = :id") suspend fun delete(id: String)
}
