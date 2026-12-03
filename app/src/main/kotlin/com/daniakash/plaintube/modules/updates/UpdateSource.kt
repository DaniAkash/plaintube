package com.daniakash.plaintube.modules.updates

import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

const val REPO_URL = "https://github.com/DaniAkash/plaintube"

const val RELEASES_URL = "$REPO_URL/releases"

private const val MANIFEST_PATH = "DaniAkash/plaintube/releases/latest/download/update.json"
private const val MAX_BYTES = 64L * 1024
private const val NOT_FOUND = 404

private val GitHub = "https://github.com/".toHttpUrl()

/** What asking for the latest release came back with. */
sealed interface UpdateFetch {
  /** GitHub answered, whether or not the answer is of use. */
  sealed interface Answer : UpdateFetch

  data class Latest(val update: UpdateManifest) : Answer

  /** No release is published, so there is nothing newer. */
  data object NoRelease : Answer

  /** An error, or a file PlainTube cannot rely on. */
  data class Unusable(val reason: String) : Answer

  /** GitHub could not be reached, or not in time. */
  data class NoAnswer(val reason: String) : UpdateFetch
}

/** Where PlainTube hears about its own releases. */
fun interface UpdateSource {
  suspend fun latest(): UpdateFetch
}

/** The page of a release on GitHub, made here from its version so that no address is ever taken from a file. */
fun releasePage(update: UpdateManifest): String = "$RELEASES_URL/tag/v${update.versionName}"

/** [feeds] without its disk cache, so YouTube's and GitHub's answers never mix, and never moved from HTTPS to HTTP. */
fun updateHttpClient(feeds: OkHttpClient): OkHttpClient =
  feeds.newBuilder().cache(null).followSslRedirects(false).build()

/** PlainTube's releases on GitHub. [client] is first built off the main thread by the first check. */
fun gitHubUpdateSource(client: Lazy<OkHttpClient>, base: HttpUrl = GitHub): UpdateSource = UpdateSource {
  withContext(Dispatchers.IO) { fetchLatest(client.value, base) }
}

/** Reads the manifest of the latest release. Cancelling it ends the request. */
suspend fun fetchLatest(client: OkHttpClient, base: HttpUrl): UpdateFetch {
  val call = client.newCall(Request.Builder().url(base.newBuilder().addPathSegments(MANIFEST_PATH).build()).build())
  return suspendCancellableCoroutine { waiting ->
    waiting.invokeOnCancellation { call.cancel() }
    call.enqueue(
      object : Callback {
        override fun onFailure(call: Call, e: IOException) = waiting.resume(UpdateFetch.NoAnswer(e.reason()))

        override fun onResponse(call: Call, response: Response) =
          waiting.resume(
            try {
              response.use { it.toFetch() }
            } catch (e: IOException) {
              UpdateFetch.Unusable(e.reason())
            },
          )
      },
    )
  }
}

internal fun IOException.reason(): String = message ?: javaClass.simpleName

internal fun Response.toFetch(): UpdateFetch.Answer {
  val source = body.source()
  return when {
    code == NOT_FOUND -> UpdateFetch.NoRelease
    !isSuccessful -> UpdateFetch.Unusable("HTTP $code")
    source.request(MAX_BYTES + 1) -> UpdateFetch.Unusable("Too large")
    else -> parseManifest(source.readUtf8())?.let(UpdateFetch::Latest) ?: UpdateFetch.Unusable("Not a manifest")
  }
}
