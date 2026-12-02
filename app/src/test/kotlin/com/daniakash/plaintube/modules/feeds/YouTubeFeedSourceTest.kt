package com.daniakash.plaintube.modules.feeds

import java.time.OffsetDateTime
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Cache
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class YouTubeFeedSourceTest {
  @get:Rule val folder = TemporaryFolder()

  private val server = MockWebServer()
  private lateinit var client: OkHttpClient
  private val channel = "UCsynthChannel000000001"
  private val feed = checkNotNull(javaClass.getResource("/feeds/channel.xml")).readText()

  @Before
  fun start() {
    server.start()
    client = OkHttpClient.Builder().cache(Cache(folder.newFolder("cache"), 1024 * 1024)).build()
  }

  @After fun stop() = server.close()

  private fun source() = youTubeFeedSource(lazyOf(client), server.url("/"))

  private fun ok(cacheControl: String, etag: String? = null) =
    MockResponse.Builder()
      .code(200)
      .addHeader("Content-Type", "text/xml; charset=UTF-8")
      .addHeader("Cache-Control", cacheControl)
      .apply { if (etag != null) addHeader("ETag", etag) }
      .body(feed)
      .build()

  private fun code(code: Int) = MockResponse.Builder().code(code).build()

  @Test
  fun readsUploadsShortsAndTitlesFromTheChannelFeed() = runTest {
    server.enqueue(ok("public, max-age=900"))

    val fetch = source().latest(channel) as ChannelFetch.Videos

    val request = server.takeRequest()
    assertEquals("/feeds/videos.xml", request.url.encodedPath)
    assertEquals(channel, request.url.queryParameter("channel_id"))
    assertFalse(fetch.fromCache)
    assertEquals("Synthetic Workshop", fetch.channelName)
    assertEquals(listOf("synthVid001", "synthShort1", "synthVid_03"), fetch.videos.map { it.id })
    val (kite, short, unicode) = fetch.videos
    assertEquals("Building a kite from scrap & string", kite.title)
    assertEquals(OffsetDateTime.parse("2026-11-25T20:00:15Z").toInstant().toEpochMilli(), kite.publishedAt)
    assertEquals(channel, kite.channelId)
    assertFalse(kite.isShort)
    assertTrue(short.isShort)
    assertEquals("Ölçü, 計測 and ✂️ in one title", unicode.title)
    assertEquals(OffsetDateTime.parse("2026-11-01T05:00:00Z").toInstant().toEpochMilli(), unicode.publishedAt)
  }

  @Test
  fun aFeedYouTubeSaysIsFreshIsNotAskedForAgain() = runTest {
    server.enqueue(ok("public, max-age=900"))
    source().latest(channel)

    val again = source().latest(channel) as ChannelFetch.Videos

    assertEquals(1, server.requestCount)
    assertTrue(again.fromCache)
    assertEquals(3, again.videos.size)
  }

  @Test
  fun aStaleFeedIsCheckedAndNotModifiedKeepsTheCopy() = runTest {
    server.enqueue(ok("public, max-age=0", etag = "\"v1\""))
    server.enqueue(code(304))
    source().latest(channel)

    val again = source().latest(channel) as ChannelFetch.Videos

    server.takeRequest()
    assertEquals("\"v1\"", server.takeRequest().headers["If-None-Match"])
    assertTrue(again.fromCache)
    assertEquals(3, again.videos.size)
  }

  @Test
  fun statusCodesBecomeReasons() = runTest {
    listOf(404, 403, 429, 503).forEach { server.enqueue(code(it)) }
    val source = source()
    assertEquals(ChannelFetch.NotFound, source.latest(channel))
    assertEquals(ChannelFetch.Refused(403), source.latest(channel))
    assertEquals(ChannelFetch.Refused(429), source.latest(channel))
    assertEquals(ChannelFetch.Failed("HTTP 503"), source.latest(channel))
  }

  @Test
  fun anUnreachableServerIsAFailureNotACrash() = runTest {
    val url = server.url("/")
    server.close()
    val fetch = youTubeFeedSource(lazyOf(client), url).latest(channel)
    assertTrue(fetch is ChannelFetch.Failed)
  }

  @Test
  fun tooManyRequestsStopsTheRefresh() = runTest {
    server.enqueue(ok("no-store"))
    repeat(PARALLEL_CHECKS + 1) { server.enqueue(code(429)) }
    val channels = (1..12).map { "UCsynthChannel${it.toString().padStart(9, '0')}" }
    val recorded = mutableListOf<ChannelResult>()
    val queue =
      CheckQueue(next = { limit, skip -> channels.filter { it !in skip }.take(limit) }, record = { recorded += it })

    val result = checkDueChannels(queue, source(), random = Random(3))

    assertEquals(StopReason.Refused, (result as RefreshResult.Stopped).reason)
    assertTrue(server.requestCount <= 1 + PARALLEL_CHECKS)
    // Only the one answer that came back with uploads can be saved; refused channels stay due.
    assertTrue(recorded.size <= 1 && recorded.all { it.fetch is ChannelFetch.Videos })
  }

  @Test
  fun feedAddressesCarryTheChannelId() {
    assertEquals(
      "https://www.youtube.com/feeds/videos.xml?channel_id=$channel",
      channelFeedUrl(channel).toString(),
    )
  }
}
