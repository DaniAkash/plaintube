package com.daniakash.plaintube.screens.folder

import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.format.totalTime

/** How a folder's videos are ordered. */
enum class FolderSort(val label: String) {
  Newest("Newest"),
  Oldest("Oldest"),
  Longest("Longest"),
}

/** A folder's videos for one creator (or all of them) in the chosen order; unknown dates and lengths go last. */
fun folderVideos(videos: List<VideoEntity>, sort: FolderSort, creatorId: String?): List<VideoEntity> {
  val shown = if (creatorId == null) videos else videos.filter { it.creatorId == creatorId }
  return when (sort) {
    FolderSort.Newest ->
      shown.sortedWith(compareBy<VideoEntity> { it.publishedAt == null }.thenByDescending { it.publishedAt })
    FolderSort.Oldest -> shown.sortedWith(compareBy<VideoEntity> { it.publishedAt == null }.thenBy { it.publishedAt })
    FolderSort.Longest ->
      shown.sortedWith(compareBy<VideoEntity> { it.durationSec == null }.thenByDescending { it.durationSec })
  }
}

/** "6 channels, 90 videos, 21 hr 4 min"; the time is left out until lengths are known. */
fun folderStats(creators: Int, videos: List<VideoEntity>): String {
  val seconds = videos.sumOf { it.durationSec ?: 0 }
  val parts = listOf(plural(creators, "channel"), plural(videos.size, "video"))
  return (if (seconds > 0) parts + totalTime(seconds) else parts).joinToString(", ")
}
