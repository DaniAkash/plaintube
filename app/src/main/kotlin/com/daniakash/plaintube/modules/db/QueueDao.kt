package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert

/** The saved queue's rows; [readQueue] and [writeQueue] are the only ways in. */
@Dao
interface QueueDao {
  @Query("SELECT * FROM queue WHERE id = 0") suspend fun state(): QueueEntity?

  @Query("SELECT * FROM queue_video ORDER BY position") suspend fun videos(): List<QueueVideoEntity>

  @Upsert suspend fun saveState(state: QueueEntity)

  @Insert suspend fun insert(videos: List<QueueVideoEntity>)

  @Query("UPDATE queue_video SET played = :played WHERE videoId = :videoId")
  suspend fun setPlayed(videoId: String, played: Boolean)

  @Query("DELETE FROM queue_video") suspend fun clearVideos()

  @Query("DELETE FROM queue") suspend fun clearState()
}
