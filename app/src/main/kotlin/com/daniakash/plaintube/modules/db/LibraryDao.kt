package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A folder a creator is filed in, by name. */
data class CreatorFolder(val creatorId: String, val folderName: String)

/** Reads and upkeep that span the whole library: Library counts, backups and the 30-day limit on YouTube data. */
@Dao
interface LibraryDao {
  @Query(
    "SELECT fc.creatorId AS creatorId, f.name AS folderName FROM folder_creator fc " +
      "JOIN folder f ON f.id = fc.folderId ORDER BY f.position, f.id",
  )
  fun observeCreatorFolders(): Flow<List<CreatorFolder>>

  @Query("SELECT COUNT(*) FROM watch_history") fun observeHistoryCount(): Flow<Int>

  @Query(
    "SELECT id FROM video WHERE isShort = 0 AND (creatorId IN " +
      "(SELECT creatorId FROM folder_creator WHERE folderId = :folderId) " +
      "OR id IN (SELECT videoId FROM folder_video WHERE folderId = :folderId)) " +
      "ORDER BY publishedAt IS NULL, publishedAt DESC LIMIT :limit",
  )
  suspend fun latestInFolder(folderId: Long, limit: Int): List<String>

  @Query("SELECT * FROM folder ORDER BY position, id") suspend fun folders(): List<FolderEntity>

  @Query("SELECT * FROM folder_creator") suspend fun folderCreators(): List<FolderCreatorEntity>

  @Query("SELECT * FROM folder_video") suspend fun folderVideos(): List<FolderVideoEntity>

  @Query("SELECT * FROM playlist_video ORDER BY playlistId, position")
  suspend fun playlistVideos(): List<PlaylistVideoEntity>

  @Query(
    "DELETE FROM video WHERE fetchedAt < :cutoff " +
      "AND id NOT IN (SELECT videoId FROM playlist_video) " +
      "AND id NOT IN (SELECT videoId FROM folder_video) " +
      "AND id NOT IN (SELECT videoId FROM watch_history)",
  )
  suspend fun deleteStaleUnsaved(cutoff: Long): Int

  @Query(
    "UPDATE video SET title = '', publishedAt = NULL, durationSec = NULL WHERE fetchedAt < :cutoff " +
      "AND (title != '' OR publishedAt IS NOT NULL OR durationSec IS NOT NULL)",
  )
  suspend fun hideStaleSaved(cutoff: Long): Int
}
