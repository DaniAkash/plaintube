package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
  @Upsert suspend fun record(entries: List<WatchHistoryEntity>)

  @Query(
    "SELECT h.videoId, h.watchedAt, v.title, v.creatorId FROM watch_history h " +
      "LEFT JOIN video v ON v.id = h.videoId ORDER BY h.watchedAt DESC",
  )
  fun observe(): Flow<List<HistoryRow>>

  @Query("DELETE FROM watch_history") suspend fun clear()

  @Query("SELECT EXISTS(SELECT 1 FROM watch_history WHERE videoId = :videoId)")
  fun observeWatched(videoId: String): Flow<Boolean>

  @Query("DELETE FROM watch_history WHERE videoId = :videoId") suspend fun forget(videoId: String)

  @Upsert suspend fun saveProgress(progress: PlaybackProgressEntity)

  @Query("SELECT * FROM playback_progress WHERE videoId = :videoId")
  suspend fun progress(videoId: String): PlaybackProgressEntity?

  @Query("DELETE FROM playback_progress WHERE videoId = :videoId") suspend fun clearProgress(videoId: String)
}
