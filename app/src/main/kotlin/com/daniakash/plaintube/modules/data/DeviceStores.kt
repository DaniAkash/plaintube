package com.daniakash.plaintube.modules.data

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import coil3.SingletonImageLoader
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/** The caches PlainTube keeps outside its database and settings, and how to empty each. */
data class DeviceStores(
  val clearHttpCache: suspend () -> Unit = {},
  val clearImages: suspend () -> Unit = {},
  val clearWeb: suspend (Context) -> Unit = {},
)

/** The real stores: the feed HTTP cache, Coil's thumbnail caches, and the WebView's cookies, storage and cache. */
fun deviceStores(context: Context, feeds: Lazy<OkHttpClient>): DeviceStores {
  val app = context.applicationContext
  return DeviceStores(
    clearHttpCache = { withContext(Dispatchers.IO) { feeds.value.cache?.evictAll() } },
    clearImages = {
      val images = SingletonImageLoader.get(app)
      images.memoryCache?.clear()
      withContext(Dispatchers.IO) { images.diskCache?.clear() }
    },
    clearWeb = { host -> withContext(Dispatchers.Main) { clearWebData(host) } },
  )
}

/** Removes every cookie, all web storage and the WebView's HTTP cache. [host] must be an activity's context. */
suspend fun clearWebData(host: Context) {
  val cookies = CookieManager.getInstance()
  suspendCancellableCoroutine { done -> cookies.removeAllCookies { done.resume(Unit) } }
  cookies.flush()
  WebStorage.getInstance().deleteAllData()
  // The HTTP cache is shared by every WebView in the app, so a short-lived one can empty it.
  WebView(host).apply {
    clearCache(true)
    destroy()
  }
}
