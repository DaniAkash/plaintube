package com.daniakash.plaintube.modules.db

import androidx.room.withTransaction

const val WATCH_LATER_ID = "WL"

/** The Watch later playlist, made on first use when no import brought one. */
suspend fun PlainTubeDatabase.ensureWatchLater(): PlaylistEntity = withTransaction {
  playlists().watchLater()
    ?: PlaylistEntity(WATCH_LATER_ID, "Watch later", source = "local", isWatchLater = true, position = 0).also {
      playlists().upsert(it)
    }
}

/** Saves [videoId] to Watch later, or takes it out if it is there; returns whether it is saved now. */
suspend fun PlainTubeDatabase.toggleWatchLater(videoId: String): Boolean = withTransaction {
  togglePlaylistVideo(ensureWatchLater().id, videoId)
}

/** "Playlist 3" for the third playlist the user makes; Watch later does not count. */
fun newPlaylistName(existing: List<PlaylistEntity>): String = "Playlist ${existing.count { !it.isWatchLater } + 1}"

/**
 * Adds a playlist at the end and returns its ID. Unless [named], it stays out of the list until it holds a video, so an
 * abandoned new playlist leaves nothing behind.
 */
suspend fun PlainTubeDatabase.createPlaylist(
  name: String,
  now: Long,
  named: Boolean = true,
  videoIds: List<String> = emptyList(),
): String = withTransaction {
  val all = playlists().all()
  val id = "L$now${all.size}"
  playlists().upsert(PlaylistEntity(id, name.trim(), source = "local", named = named, position = all.size))
  reorderPlaylist(id, videoIds)
  id
}

/** Renames a playlist; a blank name becomes "Untitled playlist". */
suspend fun PlainTubeDatabase.renamePlaylist(id: String, name: String) = withTransaction {
  playlists().get(id)?.let {
    playlists().upsert(it.copy(name = name.trim().ifEmpty { "Untitled playlist" }, named = true))
  }
}

/** [ids] with the item at [index] moved one place by [delta], or unchanged at either end. */
fun moveItem(ids: List<String>, index: Int, delta: Int): List<String> {
  val target = index + delta
  if (index !in ids.indices || target !in ids.indices) return ids
  return ids.toMutableList().apply { add(target, removeAt(index)) }
}

/** Moves one video up or down a playlist. */
suspend fun PlainTubeDatabase.movePlaylistVideo(playlistId: String, index: Int, delta: Int) = withTransaction {
  reorderPlaylist(playlistId, moveItem(playlists().videoIds(playlistId), index, delta))
}

/** Adds [videoId] to a playlist, or takes it out if it is there; returns whether it is in the playlist now. */
suspend fun PlainTubeDatabase.togglePlaylistVideo(playlistId: String, videoId: String): Boolean = withTransaction {
  val inside = videoId in playlists().videoIds(playlistId)
  if (inside) removeFromPlaylist(playlistId, videoId) else addToPlaylist(playlistId, videoId)
  !inside
}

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
