package com.daniakash.plaintube.modules.feeds

import android.content.Context
import java.io.File
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

private const val FEED_CACHE_BYTES = 32L * 1024 * 1024
private const val CONNECT_TIMEOUT_S = 10L
private const val CALL_TIMEOUT_S = 20L
private const val NOT_FOUND = 404
private const val FORBIDDEN = 403
private const val TOO_MANY_REQUESTS = 429
private const val MS_PER_SECOND = 1_000L

private val YouTube = "https://www.youtube.com/".toHttpUrl()

/**
 * The HTTP client for channel feeds. Its disk cache keeps each feed as long as YouTube's Cache-Control allows, so a
 * second refresh inside that window does not reach YouTube at all.
 */
fun feedHttpClient(context: Context): OkHttpClient =
  OkHttpClient.Builder()
    .cache(Cache(File(context.cacheDir, "feeds"), FEED_CACHE_BYTES))
    .connectTimeout(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
    .callTimeout(CALL_TIMEOUT_S, TimeUnit.SECONDS)
    .build()

/** The address of a channel's public feed of latest uploads. */
fun channelFeedUrl(channelId: String, base: HttpUrl = YouTube): HttpUrl =
  base.newBuilder().addPathSegments("feeds/videos.xml").addQueryParameter("channel_id", channelId).build()

/**
 * Latest uploads from each channel's public feed on youtube.com, the only source PlainTube reads. [client] is first
 * built on the IO thread by the first fetch.
 */
fun youTubeFeedSource(
  client: Lazy<OkHttpClient>,
  base: HttpUrl = YouTube,
  now: () -> Long = System::currentTimeMillis,
): ChannelVideoSource = ChannelVideoSource { id ->
  withContext(Dispatchers.IO) {
    try {
      client.value.newCall(Request.Builder().url(channelFeedUrl(id, base)).build()).execute().use {
        it.toFetch(id, now())
      }
    } catch (e: IOException) {
      ChannelFetch.Failed(e.message ?: e.javaClass.simpleName)
    }
  }
}

private fun Response.toFetch(channelId: String, now: Long): ChannelFetch =
  when {
    isSuccessful ->
      body.string().let { xml ->
        ChannelFetch.Videos(
          parseChannelFeed(xml, channelId),
          fromCache = cameFromCache(),
          channelName = parseChannelName(xml),
        )
      }
    code == NOT_FOUND -> ChannelFetch.NotFound
    code == FORBIDDEN || code == TOO_MANY_REQUESTS ->
      ChannelFetch.Refused(code, retryAfterMs(header("Retry-After"), now))
    else -> ChannelFetch.Failed("HTTP $code")
  }

/**
 * How long a Retry-After header asks to wait from [now], in milliseconds: it is either a number of seconds or an HTTP
 * date. Null when absent or unreadable; never negative.
 */
fun retryAfterMs(value: String?, now: Long): Long? {
  val text = value?.trim().orEmpty()
  val seconds = text.toLongOrNull()
  return when {
    text.isEmpty() -> null
    seconds != null -> (seconds * MS_PER_SECOND).coerceAtLeast(0)
    else -> httpDateMs(text)?.let { (it - now).coerceAtLeast(0) }
  }
}

private fun httpDateMs(text: String): Long? =
  try {
    ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
  } catch (_: DateTimeParseException) {
    null
  }

/** Served from the disk cache, either without asking or after YouTube answered 304 Not Modified. */
private fun Response.cameFromCache(): Boolean = cacheResponse != null
