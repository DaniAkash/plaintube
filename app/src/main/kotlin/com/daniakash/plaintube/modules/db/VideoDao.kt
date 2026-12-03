package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
  @Upsert suspend fun upsert(videos: List<VideoEntity>)

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIfAbsent(videos: List<VideoEntity>)

  @Query("SELECT id FROM video WHERE isShort = 1") suspend fun shortIds(): List<String>

  @Query("SELECT * FROM video WHERE id = :id") suspend fun get(id: String): VideoEntity?

  @Query("SELECT * FROM video WHERE id IN (:ids)") suspend fun getAll(ids: List<String>): List<VideoEntity>

  @Query(
    "SELECT video.* FROM video JOIN creator ON creator.id = video.creatorId " +
      "WHERE creator.followed = 1 AND creator.hidden = 0 AND video.isShort = 0 AND video.publishedAt IS NOT NULL " +
      "ORDER BY video.publishedAt DESC LIMIT :limit",
  )
  fun observeFeed(limit: Int): Flow<List<VideoEntity>>

  @Query(
    "SELECT video.* FROM video JOIN video_fts ON video.rowid = video_fts.rowid " +
      "WHERE video_fts MATCH :match ORDER BY video.publishedAt DESC",
  )
  suspend fun search(match: String): List<VideoEntity>

  @Query(
    "SELECT * FROM video WHERE creatorId = :creatorId AND isShort = 0 ORDER BY publishedAt IS NULL, publishedAt DESC",
  )
  fun observeByCreator(creatorId: String): Flow<List<VideoEntity>>

  @Query(
    "SELECT id FROM video WHERE isShort = 0 AND (creatorId IN " +
      "(SELECT creatorId FROM folder_creator WHERE folderId = :folderId) " +
      "OR id IN (SELECT videoId FROM folder_video WHERE folderId = :folderId)) AND " +
      NOT_HIDDEN_CREATOR +
      " ORDER BY publishedAt IS NULL, publishedAt DESC",
  )
  suspend fun idsInFolder(folderId: Long): List<String>

  @Query(
    "DELETE FROM video WHERE creatorId = :creatorId " +
      "AND id NOT IN (SELECT videoId FROM playlist_video) " +
      "AND id NOT IN (SELECT videoId FROM folder_video) " +
      "AND id NOT IN (SELECT videoId FROM watch_history) " +
      "AND id NOT IN (SELECT videoId FROM queue_video)",
  )
  suspend fun deleteUnsavedBy(creatorId: String)

  @Query("UPDATE video SET durationSec = :seconds WHERE id = :id") suspend fun setDuration(id: String, seconds: Int)
}
