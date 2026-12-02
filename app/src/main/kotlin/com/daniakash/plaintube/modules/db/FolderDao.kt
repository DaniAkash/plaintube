package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
  @Insert suspend fun insert(folder: FolderEntity): Long

  @Query("SELECT COUNT(*) FROM folder") suspend fun count(): Int

  @Query("UPDATE folder SET name = :name, color = :color WHERE id = :id")
  suspend fun update(id: Long, name: String, color: String)

  @Query("DELETE FROM folder WHERE id = :id") suspend fun delete(id: Long)

  @Query(
    "SELECT folder.*, " +
      "(SELECT COUNT(*) FROM folder_creator fc WHERE fc.folderId = folder.id) AS creatorCount, " +
      "(SELECT COUNT(*) FROM video v WHERE v.isShort = 0 AND (v.creatorId IN " +
      "(SELECT creatorId FROM folder_creator fc2 WHERE fc2.folderId = folder.id) OR v.id IN " +
      "(SELECT videoId FROM folder_video fv WHERE fv.folderId = folder.id))) AS videoCount " +
      "FROM folder ORDER BY position, id",
  )
  fun observeSummaries(): Flow<List<FolderSummary>>

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addCreators(links: List<FolderCreatorEntity>)

  @Query("DELETE FROM folder_creator WHERE folderId = :folderId AND creatorId = :creatorId")
  suspend fun removeCreator(folderId: Long, creatorId: String)

  @Query(
    "SELECT creator.* FROM creator JOIN folder_creator fc ON fc.creatorId = creator.id " +
      "WHERE fc.folderId = :folderId ORDER BY creator.name COLLATE NOCASE",
  )
  fun observeCreators(folderId: Long): Flow<List<CreatorEntity>>

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun pinVideo(link: FolderVideoEntity)

  @Query(
    "SELECT * FROM video WHERE isShort = 0 AND (creatorId IN " +
      "(SELECT creatorId FROM folder_creator WHERE folderId = :folderId) " +
      "OR id IN (SELECT videoId FROM folder_video WHERE folderId = :folderId)) " +
      "ORDER BY publishedAt IS NULL, publishedAt DESC",
  )
  fun observeVideos(folderId: Long): Flow<List<VideoEntity>>

  @Query("SELECT * FROM folder WHERE name LIKE '%' || :text || '%' ORDER BY position")
  suspend fun findByName(text: String): List<FolderEntity>
}
