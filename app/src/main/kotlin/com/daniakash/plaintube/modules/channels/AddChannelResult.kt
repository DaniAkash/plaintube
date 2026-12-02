package com.daniakash.plaintube.modules.channels

import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.feeds.ChannelFetch
import com.daniakash.plaintube.modules.takeout.coinColor

/** How adding a channel by its ID went. */
sealed interface AddChannelResult {
  /** Now followed and unsorted. */
  data class Added(val name: String) : AddChannelResult

  /** It was hidden; adding it again showed it. */
  data class Shown(val name: String) : AddChannelResult

  data class AlreadyFollowed(val name: String) : AddChannelResult

  data object NotFound : AddChannelResult

  data object Unreachable : AddChannelResult

  /** YouTube asked for a pause, or today's requests are used up. */
  data object Paused : AddChannelResult
}

/**
 * Follows the channel [id]. A channel already followed is left as it is, or shown again when hidden. Otherwise its
 * public feed is read once with [fetch], to check the channel exists and learn its name; the regular refresh brings in
 * its videos. [fetch] gives null when no request may be sent now.
 */
suspend fun PlainTubeDatabase.addChannel(
  id: String,
  fetch: suspend (String) -> ChannelFetch?,
  now: Long,
): AddChannelResult {
  val known = creators().get(id)
  return when {
    known != null && known.followed && known.hidden -> {
      library().setHidden(id, false)
      AddChannelResult.Shown(known.name)
    }
    known != null && known.followed -> AddChannelResult.AlreadyFollowed(known.name)
    else -> follow(id, known, fetch(id), now)
  }
}

private suspend fun PlainTubeDatabase.follow(
  id: String,
  known: CreatorEntity?,
  fetch: ChannelFetch?,
  now: Long,
): AddChannelResult =
  when (fetch) {
    is ChannelFetch.Videos -> {
      val name = fetch.channelName?.takeIf { it.isNotBlank() } ?: known?.name?.takeIf { it.isNotBlank() } ?: id
      creators()
        .upsert(
          listOf(
            known?.copy(name = name, followed = true, hidden = false)
              ?: CreatorEntity(id, name, channelUrl(id), coinColor(id).name, addedAt = now, source = "link"),
          ),
        )
      AddChannelResult.Added(name)
    }
    ChannelFetch.NotFound -> AddChannelResult.NotFound
    is ChannelFetch.Failed -> AddChannelResult.Unreachable
    is ChannelFetch.Refused,
    null -> AddChannelResult.Paused
  }

/** The channel's page on youtube.com, kept as its link. */
fun channelUrl(id: String): String = "https://www.youtube.com/channel/$id"
