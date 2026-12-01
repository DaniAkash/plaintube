package com.daniakash.plaintube.modules.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

/** A YouTube channel. [followed] is false for channels known only from watch history. */
@Entity(tableName = "creator")
data class CreatorEntity(
  @PrimaryKey val id: String,
  val name: String,
  val url: String,
  val color: String,
  val addedAt: Long,
  val source: String,
  val followed: Boolean = true,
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
