package com.daniakash.plaintube.modules.handoff

import com.daniakash.plaintube.modules.playback.isVideoId

/** YouTube takes this many videos in one link and drops the rest without a word. */
const val VIDEOS_PER_LINK = 50

/** A video ID is 64 bits in base64, so its last letter can only be one of 16. A wrong one breaks the whole list. */
private val ListedId = Regex("[A-Za-z0-9_-]{10}[AEIMQUYcgkosw048]")

/** The videos of [videoIds] that can go in a link, in their order. */
fun linkable(videoIds: List<String>): List<String> = videoIds.filter(ListedId::matches)

/**
 * The address that opens [videoIds] in YouTube in this order, starting with the first; one video has its plain watch
 * page. Null when none of them can be a video. YouTube documents no link for a list of videos, so should it change,
 * this is the one place to edit.
 */
fun youTubeUrl(videoIds: List<String>): String? {
  if (videoIds.size == 1) return videoIds.single().takeIf(::isVideoId)?.let(::watchUrl)
  val ids = linkable(videoIds).take(VIDEOS_PER_LINK)
  return if (ids.size > 1) "https://www.youtube.com/watch_videos?video_ids=${ids.joinToString(",")}"
  else ids.firstOrNull()?.let(::watchUrl)
}
