package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** How many uploads a channel's feed lists, newest first. */
const val FEED_WINDOW = 15

/**
 * A video whose details were confirmed since :cutoff without being written again: its creator's feed was read since
 * then, and it is among the [FEED_WINDOW] newest uploads that feed lists.
 */
private const val CONFIRMED_BY_FEED =
  "(video.publishedAt IS NOT NULL " +
    "AND video.creatorId IN (SELECT creatorId FROM channel_check WHERE lastSuccessAt >= :cutoff) " +
    "AND video.publishedAt >= COALESCE((SELECT v2.publishedAt FROM video v2 " +
    "WHERE v2.creatorId = video.creatorId AND v2.publishedAt IS NOT NULL " +
    "ORDER BY v2.publishedAt DESC LIMIT 1 OFFSET ${FEED_WINDOW - 1}), 0))"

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

  /** Hides the channel [id] from Home, folders, search and refresh, or shows it again. */
  @Query("UPDATE creator SET hidden = :hidden WHERE id = :id") suspend fun setHidden(id: String, hidden: Boolean)

  @Query("SELECT * FROM creator WHERE hidden = 1 ORDER BY name COLLATE NOCASE")
  fun observeHidden(): Flow<List<CreatorEntity>>

  @Query(
    "SELECT id FROM video WHERE isShort = 0 AND (creatorId IN " +
      "(SELECT creatorId FROM folder_creator WHERE folderId = :folderId) " +
      "OR id IN (SELECT videoId FROM folder_video WHERE folderId = :folderId)) AND " +
      NOT_HIDDEN_CREATOR +
      " ORDER BY publishedAt IS NULL, publishedAt DESC LIMIT :limit",
  )
  suspend fun latestInFolder(folderId: Long, limit: Int): List<String>

  @Query("SELECT * FROM folder ORDER BY position, id") suspend fun folders(): List<FolderEntity>

  @Query("SELECT * FROM folder_creator") suspend fun folderCreators(): List<FolderCreatorEntity>

  @Query("SELECT * FROM folder_video") suspend fun folderVideos(): List<FolderVideoEntity>

  @Query("SELECT * FROM playlist_video ORDER BY playlistId, position")
  suspend fun playlistVideos(): List<PlaylistVideoEntity>

  @Query(
    "DELETE FROM video WHERE fetchedAt < :cutoff AND NOT " +
      CONFIRMED_BY_FEED +
      " AND id NOT IN (SELECT videoId FROM playlist_video) " +
      "AND id NOT IN (SELECT videoId FROM folder_video) " +
      "AND id NOT IN (SELECT videoId FROM watch_history)",
  )
  suspend fun deleteStaleUnsaved(cutoff: Long): Int

  @Query(
    "UPDATE video SET title = '', publishedAt = NULL, durationSec = NULL WHERE fetchedAt < :cutoff AND NOT " +
      CONFIRMED_BY_FEED +
      " AND (title != '' OR publishedAt IS NOT NULL OR durationSec IS NOT NULL)",
  )
  suspend fun hideStaleSaved(cutoff: Long): Int
}
