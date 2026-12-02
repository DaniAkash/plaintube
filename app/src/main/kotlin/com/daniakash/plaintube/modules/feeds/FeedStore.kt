package com.daniakash.plaintube.modules.feeds

import androidx.room.withTransaction
import com.daniakash.plaintube.modules.data.KEEP_YOUTUBE_DATA_MS
import com.daniakash.plaintube.modules.db.ChannelCheckEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.db.VideoEntity
import java.security.MessageDigest
import kotlin.random.Random

private const val IDS_PER_QUERY = 500
private const val HASH_HEX_CHARS = 32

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

/** True when writing [next] over [existing] would change what the library shows, ignoring when it was fetched. */
private fun changes(existing: VideoEntity?, next: VideoEntity): Boolean =
  existing == null || existing.copy(fetchedAt = next.fetchedAt) != next

/** A short fingerprint of what a feed lists: each upload's ID, title, date and whether it is a Short, in order. */
fun feedHash(videos: List<FeedVideo>): String {
  val digest = MessageDigest.getInstance("SHA-256")
  videos.forEach {
    digest.update("${it.id}\u0000${it.title}\u0000${it.publishedAt}\u0000${it.isShort}\n".toByteArray())
  }
  return digest.digest().joinToString("") { "%02x".format(it) }.take(HASH_HEX_CHARS)
}

/**
 * Saves feed uploads that are new or changed, merged with what the library already knows about them, and returns how
 * many rows were written. Uploads the library already holds exactly as listed are left alone.
 */
suspend fun PlainTubeDatabase.storeFeedVideos(videos: List<FeedVideo>, now: Long): Int = withTransaction {
  val unique = videos.distinctBy { it.id }
  val known = unique.map { it.id }.chunked(IDS_PER_QUERY).flatMap { videos().getAll(it) }.associateBy { it.id }
  val rows = unique.map { it.toEntity(known[it.id], now) }.filter { changes(known[it.id], it) }
  if (rows.isNotEmpty()) videos().upsert(rows)
  rows.size
}

/** What one save wrote: check rows, video rows, and how many feeds were the same as last time. */
data class SaveCounts(val checks: Int, val videos: Int, val unchanged: Int)

/**
 * Saves a batch of answers in one transaction: each channel's check row, and the uploads of feeds that changed since
 * they were last read. A feed whose fingerprint matches the last successful read in the past 30 days writes no videos.
 * Answers for creators deleted meanwhile are dropped.
 */
suspend fun PlainTubeDatabase.recordChecks(
  results: List<ChannelResult>,
  now: Long,
  random: Random = Random.Default,
): SaveCounts = withTransaction {
  val existing = channelChecks().existingCreators(results.map { it.channelId }).toSet()
  val kept = results.filter { it.channelId in existing }
  val previous = channelChecks().getAll(kept.map { it.channelId }).associateBy { it.creatorId }
  val hashes = kept.associate { r -> r.channelId to (r.fetch as? ChannelFetch.Videos)?.let { feedHash(it.videos) } }
  val same = kept.filter { r -> hashes[r.channelId]?.let { previous[r.channelId].matches(it, now) } == true }
  val changed = (kept - same.toSet()).flatMap { (it.fetch as? ChannelFetch.Videos)?.videos.orEmpty() }
  val written = if (changed.isEmpty()) 0 else storeFeedVideos(changed, now)
  val sameIds = same.map { it.channelId }.toSet()
  channelChecks()
    .upsert(
      kept.map {
        nextCheck(previous[it.channelId], it.channelId, it.fetch, now, random, it.channelId in sameIds)
          .copy(feedHash = hashes[it.channelId] ?: previous[it.channelId]?.feedHash)
      },
    )
  SaveCounts(checks = kept.size, videos = written, unchanged = same.size)
}

private fun ChannelCheckEntity?.matches(hash: String, now: Long): Boolean =
  this != null && feedHash == hash && (lastSuccessAt ?: 0) >= now - KEEP_YOUTUBE_DATA_MS
