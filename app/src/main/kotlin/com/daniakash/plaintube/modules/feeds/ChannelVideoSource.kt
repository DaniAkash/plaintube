package com.daniakash.plaintube.modules.feeds

/** One upload as a channel's feed lists it. [isShort] is true when the feed links it as a Short. */
data class FeedVideo(
  val id: String,
  val title: String,
  val channelId: String,
  val publishedAt: Long,
  val isShort: Boolean = false,
)

/** What asking for one channel's latest uploads gave. */
sealed interface ChannelFetch {
  /** The uploads; [fromCache] when nothing new came over the network. [channelName] is the feed's title. */
  data class Videos(val videos: List<FeedVideo>, val fromCache: Boolean = false, val channelName: String? = null) :
    ChannelFetch

  /** The channel is gone or never existed. */
  data object NotFound : ChannelFetch

  /**
   * YouTube refused or asked us to slow down (403, 429): every further request stops. [retryAfterMs] is how long its
   * Retry-After header asked to wait, when it sent one.
   */
  data class Refused(val code: Int, val retryAfterMs: Long? = null) : ChannelFetch

  /** A network error or a server error worth trying again later. */
  data class Failed(val reason: String) : ChannelFetch
}

/** Where the latest uploads of a channel come from. One implementation ships; tests use a fake. */
fun interface ChannelVideoSource {
  suspend fun latest(channelId: String): ChannelFetch
}
