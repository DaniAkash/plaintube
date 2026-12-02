package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** The saved queue's rows; [readQueue] and [writeQueue] are the only ways in. */
@Dao
interface QueueDao {
  @Query("SELECT * FROM queue WHERE id = 0") suspend fun state(): QueueEntity?

  @Query("SELECT * FROM queue_video ORDER BY position") suspend fun videos(): List<QueueVideoEntity>

  /** How long the videos after [current] run, as far as their lengths are known. */
  @Query(
    "SELECT COUNT(NULLIF(v.durationSec, 0)) AS known, SUM(v.durationSec) AS seconds " +
      "FROM queue_video q JOIN video v ON v.id = q.videoId " +
      "WHERE q.position > (SELECT position FROM queue_video WHERE videoId = :current)",
  )
  fun observeAhead(current: String): Flow<RunningTime>

  @Upsert suspend fun saveState(state: QueueEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveVideos(videos: List<QueueVideoEntity>)

  @Query("DELETE FROM queue_video WHERE videoId = :videoId") suspend fun removeVideo(videoId: String)

  @Query("DELETE FROM queue_video") suspend fun clearVideos()

  @Query("DELETE FROM queue") suspend fun clearState()
}
