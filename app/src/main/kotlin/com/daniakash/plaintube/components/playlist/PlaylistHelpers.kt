package com.daniakash.plaintube.components.playlist

import com.daniakash.plaintube.modules.db.PlaylistSummary
import com.daniakash.plaintube.modules.db.PlaylistVideoEntity
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.format.totalTime

/** How many videos a cover shows. */
const val COVER_SLOTS = 4

/** "4 videos, 12 min"; the running time only when some lengths are known. */
fun playlistSubtitle(videoCount: Int, totalSec: Int?): String =
  listOfNotNull(plural(videoCount, "video"), totalSec?.takeIf { it > 0 }?.let(::totalTime)).joinToString(", ")

/** Watch later always shows; an empty playlist the user never named or filled is left out. */
fun shownPlaylists(all: List<PlaylistSummary>): List<PlaylistSummary> = all.filter {
  it.videoCount > 0 || it.playlist.isWatchLater || it.playlist.named
}

/** The first videos of each playlist, by playlist ID, in playlist order. */
fun coversById(links: List<PlaylistVideoEntity>): Map<String, List<String>> =
  links.groupBy({ it.playlistId }, { it.videoId })

/** One whole thumbnail for a single video; otherwise a 2 x 2 grid, with blank cells when there are fewer than four. */
fun mosaicSlots(videoIds: List<String>): List<String?> =
  if (videoIds.size <= 1) listOf(videoIds.firstOrNull())
  else videoIds.take(COVER_SLOTS) + List(COVER_SLOTS - videoIds.size.coerceAtMost(COVER_SLOTS)) { null }

/** Takeout playlists say where they came from; the rest are the user's own. */
fun playlistBadge(source: String): String = if (source == "takeout") "Takeout" else "Yours"
