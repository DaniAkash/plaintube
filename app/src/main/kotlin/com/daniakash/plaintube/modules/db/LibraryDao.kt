package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** How many uploads a channel's feed lists, newest first. */
const val FEED_WINDOW = 15

/** A video among the [FEED_WINDOW] newest uploads known of its creator, which are the ones its feed lists. */
private const val IN_FEED_WINDOW =
  "(video.publishedAt IS NOT NULL " +
    "AND video.publishedAt >= COALESCE((SELECT v2.publishedAt FROM video v2 " +
    "WHERE v2.creatorId = video.creatorId AND v2.publishedAt IS NOT NULL " +
    "ORDER BY v2.publishedAt DESC LIMIT 1 OFFSET ${FEED_WINDOW - 1}), 0))"

/** Creators whose feed was read since :cutoff, which confirmed the details of every video it listed. */
private const val READ_SINCE = "(SELECT creatorId FROM channel_check WHERE lastSuccessAt >= :cutoff)"

/** Creators the next refresh checks: followed, shown and due by :renewing. */
private const val ABOUT_TO_BE_READ =
  "(SELECT c.id FROM creator c LEFT JOIN channel_check cc ON cc.creatorId = c.id " +
    "WHERE c.followed = 1 AND c.hidden = 0 AND COALESCE(cc.nextDueAt, 0) <= :renewing)"

/** A video not written since :cutoff whose details no feed read since then, or about to be read, vouches for. */
private const val STALE =
  "fetchedAt < :cutoff AND NOT (" +
    IN_FEED_WINDOW +
    " AND (video.creatorId IN " +
    READ_SINCE +
    " OR video.creatorId IN " +
    ABOUT_TO_BE_READ +
    "))"

/** Passed as the time channels are due by when no channel is about to be checked. */
const val NONE_DUE = -1L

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

  /** Deletes unsaved videos older than [cutoff], leaving those the feeds of creators due by [renewing] should renew. */
  @Query(
    "DELETE FROM video WHERE " +
      STALE +
      " AND id NOT IN (SELECT videoId FROM playlist_video) " +
      "AND id NOT IN (SELECT videoId FROM folder_video) " +
      "AND id NOT IN (SELECT videoId FROM watch_history) " +
      "AND id NOT IN (SELECT videoId FROM queue_video)",
  )
  suspend fun deleteStaleUnsaved(cutoff: Long, renewing: Long): Int

  @Query(
    "UPDATE video SET title = '', publishedAt = NULL, durationSec = NULL WHERE " +
      STALE +
      " AND (title != '' OR publishedAt IS NOT NULL OR durationSec IS NOT NULL)",
  )
  suspend fun hideStaleSaved(cutoff: Long, renewing: Long): Int
}
