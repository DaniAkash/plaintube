package com.daniakash.plaintube.modules.db

import androidx.room.Embedded

/** A folder with how many creators and videos it holds. */
data class FolderSummary(@Embedded val folder: FolderEntity, val creatorCount: Int, val videoCount: Int)

/** A history entry with the video it points at, when known. */
data class HistoryRow(val videoId: String, val watchedAt: Long, val title: String?, val creatorId: String?)

/** A feed video with who made it and how far the user got. */
data class FeedRow(
  @Embedded val video: VideoEntity,
  val creatorName: String?,
  val creatorColor: String?,
  val watchedAt: Long?,
  val positionSec: Int?,
)

/** A playlist with how many videos it holds and their known running time in seconds. */
data class PlaylistSummary(@Embedded val playlist: PlaylistEntity, val videoCount: Int, val totalSec: Int?)

/** What some videos run to: [seconds] over the [known] lengths; a channel's feed does not say how long a video is. */
data class RunningTime(val known: Int, val seconds: Int?)
