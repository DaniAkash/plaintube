package com.daniakash.plaintube.modules.db

import androidx.room.withTransaction
import com.daniakash.plaintube.ui.format.shortDate

/** Playlist names stay short enough for a cover caption. */
const val PLAYLIST_NAME_MAX = 40

/** SQLite on older phones takes fewer than a thousand values at once. */
private const val AT_ONCE = 900

/** The playlist some videos are saved as; [isNew] is false when it was there already. */
data class SavedPlaylist(val id: String, val name: String, val isNew: Boolean)

/**
 * Saves [videoIds] as a new playlist in this order, named by itself. When a playlist other than Watch later holds
 * exactly these videos in this order already, that one is the answer and nothing is written.
 */
suspend fun PlainTubeDatabase.saveAsPlaylist(videoIds: List<String>, now: Long): SavedPlaylist = withTransaction {
  val same = saved.playlistsOf(videoIds.size).firstOrNull { playlists().videoIds(it.id) == videoIds }
  if (same != null) return@withTransaction SavedPlaylist(same.id, same.name, isNew = false)
  val name = playlistName(sharedSource(videoIds) ?: "Queue", shortDate(now), playlists().all().map { it.name })
  SavedPlaylist(createPlaylist(name, now, videoIds = videoIds), name, isNew = true)
}

/** The one channel, or else the first folder, that all of [videoIds] come from. */
private suspend fun PlainTubeDatabase.sharedSource(videoIds: List<String>): String? {
  val creators = videoIds.chunked(AT_ONCE).flatMap { saved.creatorsOf(it) }.toSet()
  val known = creators.filterNotNull()
  return when {
    known.isEmpty() || known.size < creators.size -> null
    known.size == 1 -> creators().get(known.single())?.name
    else -> {
      val folders = saved.filed().groupBy({ it.folderId }, { it.creatorId })
      folders.entries.firstOrNull { it.value.containsAll(known) }?.let { saved.folderName(it.key) }
    }
  }
}

/**
 * "[what], [date]" in at most [PLAYLIST_NAME_MAX] letters, with a number when [taken] holds it already. Imports merge
 * playlists by name in any case, so two of the same name would become one.
 */
fun playlistName(what: String, date: String, taken: List<String>): String {
  val names = taken.map { it.lowercase() }.toSet()
  return generateSequence(1) { it + 1 }
    .map { n ->
      val end = if (n == 1) ", $date" else ", $date ($n)"
      what.trim().take(PLAYLIST_NAME_MAX - end.length).trimEnd() + end
    }
    .first { it.lowercase() !in names }
}
