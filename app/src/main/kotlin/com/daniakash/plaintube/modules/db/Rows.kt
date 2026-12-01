package com.daniakash.plaintube.modules.db

import androidx.room.Embedded

/** A folder with how many creators and videos it holds. */
data class FolderSummary(@Embedded val folder: FolderEntity, val creatorCount: Int, val videoCount: Int)

/** A history entry with the video it points at, when known. */
data class HistoryRow(val videoId: String, val watchedAt: Long, val title: String?, val creatorId: String?)
