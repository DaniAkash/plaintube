package com.daniakash.plaintube.modules.playback

import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.PlaybackProgressEntity
import com.daniakash.plaintube.modules.db.WatchHistoryEntity

/** Marks [videoId] watched now; playing it again moves it to the top of the history. */
suspend fun PlainTubeDatabase.recordWatch(videoId: String, now: Long) =
  history().record(listOf(WatchHistoryEntity(videoId, now)))

/** Remembers how far into [videoId] the player got. */
suspend fun PlainTubeDatabase.saveProgress(videoId: String, positionSec: Int, now: Long) =
  history().saveProgress(PlaybackProgressEntity(videoId, positionSec, now))

/** A finished video starts from the beginning next time. */
suspend fun PlainTubeDatabase.finishProgress(videoId: String) = history().clearProgress(videoId)

/** Stores the length YouTube's player reported, since channel feeds do not carry it. */
suspend fun PlainTubeDatabase.fillDuration(videoId: String, seconds: Int) {
  val known = videos().get(videoId) ?: return
  if (seconds > 0 && known.durationSec != seconds) videos().setDuration(videoId, seconds)
}

/** Where [videoId] should start: where the user left it, unless that was at the very start or end. */
suspend fun PlainTubeDatabase.resumePoint(videoId: String): Int =
  resumeAt(history().progress(videoId)?.positionSec, videos().get(videoId)?.durationSec)
