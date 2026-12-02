package com.daniakash.plaintube.modules.feeds

import androidx.room.withTransaction
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import kotlin.random.Random

private const val IDS_PER_QUERY = 500

/**
 * The row for a feed upload. Details the feed does not carry (length from the player, Made For Kids) stay as they were,
 * and a video once seen as a Short stays one.
 */
fun FeedVideo.toEntity(existing: VideoEntity?, now: Long): VideoEntity =
  VideoEntity(
    id = id,
    title = title,
    publishedAt = publishedAt,
    durationSec = existing?.durationSec,
    creatorId = channelId,
    isShort = isShort || existing?.isShort == true,
    madeForKids = existing?.madeForKids,
    fetchedAt = now,
  )

/** Saves feed uploads, merged with what the library already knows about them. */
suspend fun PlainTubeDatabase.storeFeedVideos(videos: List<FeedVideo>, now: Long) = withTransaction {
  val unique = videos.distinctBy { it.id }
  val known = unique.map { it.id }.chunked(IDS_PER_QUERY).flatMap { videos().getAll(it) }.associateBy { it.id }
  videos().upsert(unique.map { it.toEntity(known[it.id], now) })
}

/**
 * Saves a batch of answers in one transaction: the uploads they listed, and each channel's check row. Answers for
 * creators deleted meanwhile are dropped.
 */
suspend fun PlainTubeDatabase.recordChecks(
  results: List<ChannelResult>,
  now: Long,
  random: Random = Random.Default,
) = withTransaction {
  val existing = channelChecks().existingCreators(results.map { it.channelId }).toSet()
  val kept = results.filter { it.channelId in existing }
  val videos = kept.flatMap { (it.fetch as? ChannelFetch.Videos)?.videos.orEmpty() }
  if (videos.isNotEmpty()) storeFeedVideos(videos, now)
  val previous = channelChecks().getAll(kept.map { it.channelId }).associateBy { it.creatorId }
  channelChecks().upsert(kept.map { nextCheck(previous[it.channelId], it.channelId, it.fetch, now, random) })
}
