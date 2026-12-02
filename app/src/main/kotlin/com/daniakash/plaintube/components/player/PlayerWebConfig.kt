package com.daniakash.plaintube.components.player

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView

/**
 * How the player's WebView is set up. Every video is treated as made for kids: PlainTube adds no tracking of its own
 * and the WebView keeps no cookies at all. Third-party cookies being off is not enough on its own, because YouTube's
 * player sets partitioned cookies, which WebView accepts even then.
 */
data class PlayerWebConfig(
  val javaScript: Boolean,
  val domStorage: Boolean,
  val mediaNeedsGesture: Boolean,
  val fileAccess: Boolean,
  val contentAccess: Boolean,
  val cookies: Boolean,
  val thirdPartyCookies: Boolean,
  val textZoom: Int,
)

/** The one setup the player uses. */
val PLAYER_WEB_CONFIG =
  PlayerWebConfig(
    javaScript = true,
    domStorage = true,
    mediaNeedsGesture = false,
    fileAccess = false,
    contentAccess = false,
    cookies = false,
    thirdPartyCookies = false,
    textZoom = 100,
  )

/**
 * Applies [config] to [view]. Cookies are a switch for every WebView in the app, which only the player uses; any that
 * were kept before are removed.
 */
// YouTube's IFrame player is JavaScript; the page that hosts it is the app's own bundled HTML.
@SuppressLint("SetJavaScriptEnabled")
fun applyPlayerWebConfig(
  view: WebView,
  config: PlayerWebConfig = PLAYER_WEB_CONFIG,
  cookieManager: CookieManager = CookieManager.getInstance(),
) {
  view.settings.apply {
    javaScriptEnabled = config.javaScript
    domStorageEnabled = config.domStorage
    mediaPlaybackRequiresUserGesture = config.mediaNeedsGesture
    allowFileAccess = config.fileAccess
    allowContentAccess = config.contentAccess
    textZoom = config.textZoom
  }
  cookieManager.setAcceptCookie(config.cookies)
  cookieManager.setAcceptThirdPartyCookies(view, config.thirdPartyCookies)
  if (!config.cookies) cookieManager.removeAllCookies(null)
}
