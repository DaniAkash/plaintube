package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val DUE =
  "FROM creator LEFT JOIN channel_check c ON c.creatorId = creator.id " +
    "WHERE creator.followed = 1 AND creator.hidden = 0 AND COALESCE(c.nextDueAt, 0) <= :now "

/** Per-creator feed check state. A followed creator without a row has never been checked and is due now. */
@Dao
interface ChannelCheckDao {
  @Upsert suspend fun upsert(checks: List<ChannelCheckEntity>)

  @Query("SELECT * FROM channel_check WHERE creatorId = :id") suspend fun get(id: String): ChannelCheckEntity?

  @Query("SELECT * FROM channel_check WHERE creatorId = :id") fun observe(id: String): Flow<ChannelCheckEntity?>

  @Query("SELECT * FROM channel_check WHERE creatorId IN (:ids)")
  suspend fun getAll(ids: List<String>): List<ChannelCheckEntity>

  /** Followed creators due a check at [now], the longest overdue first, ties in random order. */
  @Query("SELECT creator.id " + DUE + "ORDER BY COALESCE(c.nextDueAt, 0), random() LIMIT :limit")
  suspend fun due(now: Long, limit: Int): List<String>

  @Query("SELECT COUNT(*) " + DUE) suspend fun dueCount(now: Long): Int

  @Query("SELECT MAX(lastSuccessAt) FROM channel_check") suspend fun lastSuccessAt(): Long?

  /**
   * Makes channels due at [now] that a pull may check again: those in [folderId], or in any folder when that is null,
   * or in no folder when [filed] is false. Hidden channels are left out, and so are ones checked too recently.
   */
  @Query(
    "UPDATE channel_check SET nextDueAt = :now WHERE nextDueAt > :now " +
      "AND (lastCheckedAt IS NULL OR lastCheckedAt < :now - CASE WHEN newestVideoAt > :now - $REGULAR_UPLOAD_MS " +
      "THEN $PULL_RECHECK_MS ELSE $QUIET_PULL_RECHECK_MS END) " +
      "AND creatorId IN (SELECT id FROM creator WHERE followed = 1 AND hidden = 0) " +
      "AND (creatorId IN (SELECT creatorId FROM folder_creator WHERE :folderId IS NULL OR folderId = :folderId)) " +
      "= :filed",
  )
  suspend fun dueNow(now: Long, folderId: Long?, filed: Boolean): Int

  @Query("SELECT COUNT(*) FROM creator WHERE followed = 1 AND hidden = 0") suspend fun followedCount(): Int

  /** Which of [ids] are still creators, so answers for one deleted meanwhile are not saved. */
  @Query("SELECT id FROM creator WHERE id IN (:ids)") suspend fun existingCreators(ids: List<String>): List<String>
}
