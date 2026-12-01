package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
  @Upsert suspend fun upsert(playlist: PlaylistEntity)

  @Query("SELECT * FROM playlist ORDER BY isWatchLater DESC, position") suspend fun all(): List<PlaylistEntity>

  @Query(
    "SELECT playlist.*, " +
      "(SELECT COUNT(*) FROM playlist_video pv WHERE pv.playlistId = playlist.id) AS videoCount, " +
      "(SELECT SUM(v.durationSec) FROM playlist_video pv2 JOIN video v ON v.id = pv2.videoId " +
      "WHERE pv2.playlistId = playlist.id) AS totalSec " +
      "FROM playlist ORDER BY isWatchLater DESC, position",
  )
  fun observeSummaries(): Flow<List<PlaylistSummary>>

  @Query("SELECT * FROM playlist_video WHERE position < :count ORDER BY playlistId, position")
  fun observeCovers(count: Int): Flow<List<PlaylistVideoEntity>>

  @Query("SELECT * FROM playlist WHERE id = :id") suspend fun get(id: String): PlaylistEntity?

  @Query("SELECT * FROM playlist WHERE isWatchLater = 1 LIMIT 1") suspend fun watchLater(): PlaylistEntity?

  @Query(
    "SELECT EXISTS(SELECT 1 FROM playlist_video pv JOIN playlist p ON p.id = pv.playlistId " +
      "WHERE p.isWatchLater = 1 AND pv.videoId = :videoId)",
  )
  fun observeInWatchLater(videoId: String): Flow<Boolean>

  @Query("SELECT playlistId FROM playlist_video WHERE videoId = :videoId")
  fun observePlaylistIds(videoId: String): Flow<List<String>>

  @Query("SELECT videoId FROM playlist_video WHERE playlistId = :playlistId ORDER BY position")
  suspend fun videoIds(playlistId: String): List<String>

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertLinks(links: List<PlaylistVideoEntity>)

  @Query("DELETE FROM playlist_video WHERE playlistId = :playlistId") suspend fun clear(playlistId: String)
}
