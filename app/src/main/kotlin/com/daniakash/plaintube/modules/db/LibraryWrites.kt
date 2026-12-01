package com.daniakash.plaintube.modules.db

import androidx.room.withTransaction

/** Appends [videoId] to a playlist unless it is already there. */
suspend fun PlainTubeDatabase.addToPlaylist(playlistId: String, videoId: String) = withTransaction {
  val ids = playlists().videoIds(playlistId)
  if (videoId !in ids) playlists().insertLinks(listOf(PlaylistVideoEntity(playlistId, videoId, ids.size)))
}

/** Rewrites a playlist in the given order, dropping duplicates. */
suspend fun PlainTubeDatabase.reorderPlaylist(playlistId: String, videoIds: List<String>) = withTransaction {
  playlists().clear(playlistId)
  playlists().insertLinks(videoIds.distinct().mapIndexed { i, id -> PlaylistVideoEntity(playlistId, id, i) })
}

/** Removes [videoId] from a playlist and closes the gap it leaves. */
suspend fun PlainTubeDatabase.removeFromPlaylist(playlistId: String, videoId: String) = withTransaction {
  reorderPlaylist(playlistId, playlists().videoIds(playlistId) - videoId)
}

/**
 * Removes a creator from PlainTube: their folder places and unsaved videos go; videos kept in a playlist, pinned to a
 * folder or in the history stay. Importing them again brings the creator back.
 */
suspend fun PlainTubeDatabase.removeCreator(creatorId: String) = withTransaction {
  videos().deleteUnsavedBy(creatorId)
  creators().delete(creatorId)
}
