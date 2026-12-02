package com.daniakash.plaintube.modules.db

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

private const val FEED_ROW =
  "SELECT video.*, creator.name AS creatorName, creator.color AS creatorColor, " +
    "h.watchedAt AS watchedAt, p.positionSec AS positionSec FROM video " +
    "LEFT JOIN creator ON creator.id = video.creatorId " +
    "LEFT JOIN watch_history h ON h.videoId = video.id " +
    "LEFT JOIN playback_progress p ON p.videoId = video.id "

/** A video whose channel is not hidden; videos with no known channel count as shown. */
const val NOT_HIDDEN_CREATOR =
  "(video.creatorId IS NULL OR video.creatorId NOT IN (SELECT id FROM creator WHERE hidden = 1))"

private const val IN_FOLDER =
  "(video.creatorId IN (SELECT creatorId FROM folder_creator WHERE folderId = :folderId) " +
    "OR video.id IN (SELECT videoId FROM folder_video WHERE folderId = :folderId))"

/** A followed, shown channel that sits in at least one folder. */
private const val BY_SORTED_CREATOR =
  "creator.followed = 1 AND creator.hidden = 0 AND video.creatorId IN (SELECT creatorId FROM folder_creator)"

/** A followed, shown channel that is not in any folder yet. */
private const val BY_UNSORTED_CREATOR =
  "creator.followed = 1 AND creator.hidden = 0 AND video.creatorId NOT IN (SELECT creatorId FROM folder_creator)"

private const val STARTED =
  "video.isShort = 0 AND p.positionSec > 5 AND (video.durationSec IS NULL OR p.positionSec < video.durationSec - 5)"

private const val LAST_WATCHED = "ORDER BY p.updatedAt DESC LIMIT :limit"

/** Videos with their creator and progress joined in, for every list outside Home. */
@Dao
interface FeedDao {
  @Query(
    FEED_ROW + "JOIN playlist_video pv ON pv.videoId = video.id WHERE pv.playlistId = :playlistId ORDER BY pv.position",
  )
  fun observePlaylist(playlistId: String): Flow<List<FeedRow>>

  @Query(
    FEED_ROW +
      "WHERE video.isShort = 0 AND video.title != '' AND " +
      NOT_HIDDEN_CREATOR +
      " AND (:folderId IS NULL OR " +
      IN_FOLDER +
      ") AND (:text = '' OR video.title LIKE '%' || :text || '%' OR creator.name LIKE '%' || :text || '%') " +
      "ORDER BY video.publishedAt IS NULL, video.publishedAt DESC LIMIT :limit",
  )
  fun observeLibrary(folderId: Long?, text: String, limit: Int): Flow<List<FeedRow>>

  @Query(FEED_ROW + "WHERE h.watchedAt IS NOT NULL ORDER BY h.watchedAt DESC LIMIT :limit")
  fun observeHistory(limit: Int): Flow<List<FeedRow>>

  @Query(
    FEED_ROW +
      "JOIN video_fts ON video.rowid = video_fts.rowid WHERE video_fts MATCH :match AND video.isShort = 0 AND " +
      NOT_HIDDEN_CREATOR +
      " " +
      "ORDER BY video.publishedAt IS NULL, video.publishedAt DESC LIMIT :limit",
  )
  suspend fun search(match: String, limit: Int): List<FeedRow>

  @Query(FEED_ROW + "WHERE video.id = :id") fun observeRow(id: String): Flow<FeedRow?>

  @Query(FEED_ROW + "WHERE video.id IN (:ids)") fun observeRows(ids: List<String>): Flow<List<FeedRow>>

  /** The saved queue's videos. Its length has no limit, so it is joined instead of listed by ID. */
  @Query(FEED_ROW + "JOIN queue_video q ON q.videoId = video.id ORDER BY q.position")
  fun observeQueue(): Flow<List<FeedRow>>

  @Query(
    FEED_ROW +
      "WHERE video.isShort = 0 AND " +
      NOT_HIDDEN_CREATOR +
      " AND " +
      IN_FOLDER +
      " ORDER BY video.publishedAt IS NULL, video.publishedAt DESC LIMIT :limit",
  )
  fun observeInFolder(folderId: Long, limit: Int): Flow<List<FeedRow>>

  @Query(
    FEED_ROW +
      "WHERE video.isShort = 0 AND video.creatorId = :creatorId " +
      "ORDER BY video.publishedAt IS NULL, video.publishedAt DESC LIMIT :limit",
  )
  fun observeByCreator(creatorId: String, limit: Int): Flow<List<FeedRow>>
}

/**
 * Home's feed, from the newest video down, and its Continue watching row: every sorted channel, one folder, or the
 * channels not in a folder yet.
 */
@Dao
interface HomeFeedDao {
  @Query(
    FEED_ROW +
      "WHERE video.isShort = 0 AND video.publishedAt IS NOT NULL AND " +
      BY_SORTED_CREATOR +
      " ORDER BY video.publishedAt DESC, video.id LIMIT :limit",
  )
  fun sorted(limit: Int): Flow<List<FeedRow>>

  @Query(
    FEED_ROW +
      "WHERE video.isShort = 0 AND video.publishedAt IS NOT NULL AND " +
      BY_UNSORTED_CREATOR +
      " ORDER BY video.publishedAt DESC, video.id LIMIT :limit",
  )
  fun unsorted(limit: Int): Flow<List<FeedRow>>

  @Query(
    FEED_ROW +
      "WHERE video.isShort = 0 AND video.publishedAt IS NOT NULL AND " +
      NOT_HIDDEN_CREATOR +
      " AND " +
      IN_FOLDER +
      " ORDER BY video.publishedAt DESC, video.id LIMIT :limit",
  )
  fun inFolder(folderId: Long, limit: Int): Flow<List<FeedRow>>

  @Query("$FEED_ROW WHERE $STARTED AND $BY_SORTED_CREATOR $LAST_WATCHED")
  fun continueSorted(limit: Int): Flow<List<FeedRow>>

  @Query("$FEED_ROW WHERE $STARTED AND $BY_UNSORTED_CREATOR $LAST_WATCHED")
  fun continueUnsorted(limit: Int): Flow<List<FeedRow>>

  @Query("$FEED_ROW WHERE $STARTED AND $NOT_HIDDEN_CREATOR AND $IN_FOLDER $LAST_WATCHED")
  fun continueInFolder(folderId: Long, limit: Int): Flow<List<FeedRow>>
}
