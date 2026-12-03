package com.daniakash.plaintube.modules.updates

import com.daniakash.plaintube.testing.testUpdate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Cache
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateSourceTest {
  @get:Rule val folder = TemporaryFolder()

  private val server = MockWebServer()
  private lateinit var feeds: OkHttpClient

  @Before
  fun start() {
    server.start()
    feeds = OkHttpClient.Builder().cache(Cache(folder.newFolder("cache"), 1024 * 1024)).build()
  }

  @After fun stop() = server.close()

  private suspend fun latest() = gitHubUpdateSource(lazy { updateHttpClient(feeds) }, server.url("/")).latest()

  private fun code(code: Int) = MockResponse.Builder().code(code).build()

  private fun answer(body: String) =
    MockResponse.Builder().addHeader("Cache-Control", "public, max-age=900").body(body).build()

  private suspend fun assertFails(reason: String, response: MockResponse) {
    server.enqueue(response)
    assertEquals(UpdateFetch.Unusable(reason), latest())
  }

  @Test
  fun followsTheLatestReleaseToItsManifest() = runTest {
    server.enqueue(
      MockResponse.Builder().code(302).addHeader("Location", server.url("/files/update.json").toString()).build(),
    )
    server.enqueue(answer(encodeManifest(testUpdate())))

    assertEquals(UpdateFetch.Latest(testUpdate()), latest())
    assertEquals("/DaniAkash/plaintube/releases/latest/download/update.json", server.takeRequest().url.encodedPath)
    assertEquals("/files/update.json", server.takeRequest().url.encodedPath)
  }

  @Test
  fun theRequestSaysNothingAboutThePhoneOrTheApp() = runTest {
    server.enqueue(answer(encodeManifest(testUpdate())))
    latest()

    val request = server.takeRequest()
    assertNull(request.url.query)
    assertEquals(setOf("Host", "Connection", "Accept-Encoding", "User-Agent"), request.headers.names())
    assertTrue(checkNotNull(request.headers["User-Agent"]).startsWith("okhttp/"))
  }

  @Test
  fun answersNeverComeFromTheFeedCache() = runTest {
    repeat(2) { server.enqueue(answer(encodeManifest(testUpdate()))) }
    repeat(2) { latest() }
    assertEquals(2, server.requestCount)
    assertEquals(0L, feeds.cache?.size())
  }

  @Test
  fun a404MeansNoReleaseIsPublished() = runTest {
    server.enqueue(code(404))
    assertEquals(UpdateFetch.NoRelease, latest())
  }

  @Test fun aServerErrorIsAFailure() = runTest { assertFails("HTTP 500", code(500)) }

  @Test fun aRefusalIsAFailure() = runTest { assertFails("HTTP 403", code(403)) }

  @Test
  fun aBodyOverTheLimitIsNotRead() = runTest {
    assertFails("Too large", answer(encodeManifest(testUpdate()) + " ".repeat(64 * 1024)))
  }

  @Test fun brokenJsonIsAFailure() = runTest { assertFails("Not a manifest", answer("{\"schema\": 1,")) }

  @Test
  fun anUnknownSchemaIsAFailure() = runTest {
    assertFails("Not a manifest", answer(encodeManifest(testUpdate().copy(schema = 2))))
  }

  @Test
  fun aBadVersionNameIsAFailure() = runTest {
    assertFails("Not a manifest", answer(encodeManifest(testUpdate(versionName = "../../../other"))))
  }

  @Test
  fun anUnreachableServerIsAFailureNotACrash() = runTest {
    val base = server.url("/")
    server.close()
    assertTrue(fetchLatest(feeds, base) is UpdateFetch.NoAnswer)
  }

  @Test
  fun cancellingEndsTheRequest() = runTest {
    server.enqueue(MockResponse.Builder().headersDelay(1, TimeUnit.MINUTES).build())
    val fetch = async(Dispatchers.Default) { fetchLatest(feeds, server.url("/")) }
    server.takeRequest()
    fetch.cancel()
    fetch.join()
    assertTrue(feeds.dispatcher.runningCalls().all { it.isCanceled() })
  }

  @Test
  fun theReleasePageIsBuiltFromTheVersion() {
    assertEquals("https://github.com/DaniAkash/plaintube/releases/tag/v0.2.0", releasePage(testUpdate()))
  }
}
