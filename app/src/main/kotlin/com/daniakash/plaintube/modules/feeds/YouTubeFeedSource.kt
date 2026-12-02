package com.daniakash.plaintube.modules.feeds

import android.content.Context
import java.io.File
import java.io.IOException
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
fun youTubeFeedSource(client: Lazy<OkHttpClient>, base: HttpUrl = YouTube): ChannelVideoSource =
  ChannelVideoSource { id ->
    withContext(Dispatchers.IO) {
      try {
        client.value.newCall(Request.Builder().url(channelFeedUrl(id, base)).build()).execute().use { it.toFetch(id) }
      } catch (e: IOException) {
        ChannelFetch.Failed(e.message ?: e.javaClass.simpleName)
      }
    }
  }

private fun Response.toFetch(channelId: String): ChannelFetch =
  when {
    isSuccessful -> ChannelFetch.Videos(parseChannelFeed(body.string(), channelId), fromCache = cameFromCache())
    code == NOT_FOUND -> ChannelFetch.NotFound
    code == FORBIDDEN || code == TOO_MANY_REQUESTS -> ChannelFetch.Refused(code)
    else -> ChannelFetch.Failed("HTTP $code")
  }

/** Served from the disk cache, either without asking or after YouTube answered 304 Not Modified. */
private fun Response.cameFromCache(): Boolean = cacheResponse != null
