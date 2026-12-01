package com.daniakash.plaintube.components.video

private const val EDGE_SEC = 5

/** YouTube's still frames; both stay above the 120 x 70 minimum at the sizes PlainTube shows them. */
enum class ThumbQuality(val file: String) {
  Medium("mqdefault"),
  High("hqdefault"),
}

/** The still for [videoId] on YouTube's image server. */
fun thumbnailUrl(videoId: String, quality: ThumbQuality): String = "https://i.ytimg.com/vi/$videoId/${quality.file}.jpg"

/** Where the user got to in a video, as a fraction, when it is worth showing a bar. */
fun watchProgress(positionSec: Int?, durationSec: Int?): Float? {
  if (positionSec == null || durationSec == null || durationSec <= 0) return null
  return (positionSec.toFloat() / durationSec).takeIf { positionSec > EDGE_SEC && positionSec < durationSec - EDGE_SEC }
}
