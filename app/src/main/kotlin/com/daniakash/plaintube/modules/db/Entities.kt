package com.daniakash.plaintube.modules.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A YouTube channel. [followed] is false for channels known only from watch history. A [hidden] channel stays followed
 * but is left out of Home, folders, search and refresh until the user shows it again.
 */
@Entity(tableName = "creator")
data class CreatorEntity(
  @PrimaryKey val id: String,
  val name: String,
  val url: String,
  val color: String,
  val addedAt: Long,
  val source: String,
  val followed: Boolean = true,
  @ColumnInfo(defaultValue = "0") val hidden: Boolean = false,
)

/** One video. Thumbnails derive from the ID; [publishedAt] is null for history-only videos. */
@Entity(tableName = "video", indices = [Index("creatorId"), Index("publishedAt")])
data class VideoEntity(
  @PrimaryKey val id: String,
  val title: String,
  val publishedAt: Long? = null,
  val durationSec: Int? = null,
  val creatorId: String? = null,
  val isShort: Boolean = false,
  val madeForKids: Boolean? = null,
  val fetchedAt: Long,
)

@Fts4(contentEntity = VideoEntity::class) @Entity(tableName = "video_fts") data class VideoFtsEntity(val title: String)

@Entity(tableName = "folder")
data class FolderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val color: String,
  val position: Int,
  val createdAt: Long,
)

@Entity(
  tableName = "folder_creator",
  primaryKeys = ["folderId", "creatorId"],
  indices = [Index("creatorId")],
  foreignKeys =
    [
      ForeignKey(FolderEntity::class, ["id"], ["folderId"], onDelete = ForeignKey.CASCADE),
      ForeignKey(CreatorEntity::class, ["id"], ["creatorId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class FolderCreatorEntity(val folderId: Long, val creatorId: String)

/** A video pinned to a folder although its creator lives elsewhere. */
@Entity(
  tableName = "folder_video",
  primaryKeys = ["folderId", "videoId"],
  indices = [Index("videoId")],
  foreignKeys = [ForeignKey(FolderEntity::class, ["id"], ["folderId"], onDelete = ForeignKey.CASCADE)],
)
data class FolderVideoEntity(val folderId: Long, val videoId: String)

@Entity(tableName = "playlist")
data class PlaylistEntity(
  @PrimaryKey val id: String,
  val name: String,
  val source: String,
  val isWatchLater: Boolean = false,
  val named: Boolean = true,
  val position: Int,
)

@Entity(
  tableName = "playlist_video",
  primaryKeys = ["playlistId", "videoId"],
  indices = [Index("videoId")],
  foreignKeys = [ForeignKey(PlaylistEntity::class, ["id"], ["playlistId"], onDelete = ForeignKey.CASCADE)],
)
data class PlaylistVideoEntity(val playlistId: String, val videoId: String, val position: Int)

@Entity(tableName = "watch_history", indices = [Index("watchedAt")])
data class WatchHistoryEntity(@PrimaryKey val videoId: String, val watchedAt: Long)

@Entity(tableName = "playback_progress")
data class PlaybackProgressEntity(@PrimaryKey val videoId: String, val positionSec: Int, val updatedAt: Long)

/** How the last check of a creator's feed went. */
enum class CheckStatus {
  Ok,
  Unchanged,
  NotFound,
  Failed,
  Refused,
}

/**
 * Where checking one followed creator's feed stands: when it was last asked and last answered, the newest upload seen,
 * a hash of the feed's entries, consecutive failures and 404s, and when it may be asked again. Times are epoch millis.
 */
@Entity(
  tableName = "channel_check",
  indices = [Index("nextDueAt")],
  foreignKeys = [ForeignKey(CreatorEntity::class, ["id"], ["creatorId"], onDelete = ForeignKey.CASCADE)],
)
data class ChannelCheckEntity(
  @PrimaryKey val creatorId: String,
  val lastCheckedAt: Long? = null,
  val lastSuccessAt: Long? = null,
  val newestVideoAt: Long? = null,
  val feedHash: String? = null,
  val failures: Int = 0,
  val notFoundRun: Int = 0,
  val nextDueAt: Long = 0,
  val lastStatus: CheckStatus? = null,
)

/** The one queue's state; its videos are in [QueueVideoEntity]. */
@Entity(tableName = "queue")
data class QueueEntity(
  @PrimaryKey val id: Int = 0,
  val currentVideoId: String,
  val ended: Boolean,
  val folderId: Long?,
)

/** A queued video; [played] is true once it was watched to its end. Where the user left it is in the progress table. */
@Entity(tableName = "queue_video")
data class QueueVideoEntity(@PrimaryKey val videoId: String, val position: Int, val played: Boolean)
