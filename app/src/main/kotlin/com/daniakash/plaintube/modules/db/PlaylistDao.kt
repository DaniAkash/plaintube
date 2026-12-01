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

  @Query("SELECT * FROM playlist ORDER BY isWatchLater DESC, position") fun observeAll(): Flow<List<PlaylistEntity>>

  @Query("SELECT * FROM playlist ORDER BY isWatchLater DESC, position") suspend fun all(): List<PlaylistEntity>

  @Query("DELETE FROM playlist WHERE id = :id") suspend fun delete(id: String)

  @Query(
    "SELECT video.* FROM video JOIN playlist_video pv ON pv.videoId = video.id " +
      "WHERE pv.playlistId = :playlistId ORDER BY pv.position",
  )
  fun observeVideos(playlistId: String): Flow<List<VideoEntity>>

  @Query("SELECT videoId FROM playlist_video WHERE playlistId = :playlistId ORDER BY position")
  suspend fun videoIds(playlistId: String): List<String>

  @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertLinks(links: List<PlaylistVideoEntity>)

  @Query("DELETE FROM playlist_video WHERE playlistId = :playlistId") suspend fun clear(playlistId: String)
}
