package com.daniakash.plaintube.components.player

import android.annotation.SuppressLint
import android.content.Context
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.daniakash.plaintube.modules.handoff.LinkTarget
import com.daniakash.plaintube.modules.handoff.linkTarget
import com.daniakash.plaintube.modules.handoff.openOutside
import com.daniakash.plaintube.modules.playback.PAUSE_SCRIPT
import com.daniakash.plaintube.modules.playback.PLAY_SCRIPT
import com.daniakash.plaintube.modules.playback.PlaybackState
import com.daniakash.plaintube.modules.playback.PlayerEvent
import com.daniakash.plaintube.modules.playback.loadVideoScript
import com.daniakash.plaintube.modules.playback.parsePlayerMessage
import com.daniakash.plaintube.modules.playback.playerBaseUrl
import com.daniakash.plaintube.modules.playback.playerOrigin

/** What the app knows about YouTube's player right now. */
data class PlayerStatus(
  val videoId: String? = null,
  val ready: Boolean = false,
  val playback: PlaybackState = PlaybackState.Unstarted,
  val durationSec: Int? = null,
  val errorCode: Int? = null,
)

/** The status once [event] has happened. */
fun PlayerStatus.after(event: PlayerEvent): PlayerStatus =
  when (event) {
    PlayerEvent.ApiLoaded -> this
    PlayerEvent.Ready -> copy(ready = true)
    is PlayerEvent.StateChanged -> copy(playback = event.state)
    is PlayerEvent.Failed -> copy(errorCode = event.code, playback = PlaybackState.Unstarted)
    is PlayerEvent.Duration -> copy(durationSec = event.seconds)
  }

/**
 * The one YouTube player: a WebView that lives as long as the activity, so it can move between screens without
 * reloading. Talks to its page through an origin-restricted message channel; never changes the player itself.
 */
class EmbedPlayer(context: Context) {
  private val applicationId = context.packageName
  private val pageHtml = context.assets.open("player/player.html").bufferedReader().use { it.readText() }
  private val queued = mutableListOf<String>()
  private var pageLoaded = false

  var status by mutableStateOf(PlayerStatus())
    private set

  private val context = context

  /** The WebView now hosting the player; replaced if Android kills its renderer. */
  var webView: WebView by mutableStateOf(WebView(context).also(::configure))
    private set

  /** Loads [videoId]; with [autoplay] it starts as soon as YouTube's player is ready. */
  fun load(videoId: String, startSeconds: Int = 0, autoplay: Boolean = true) {
    val script = loadVideoScript(videoId, startSeconds, autoplay) ?: return
    status = PlayerStatus(videoId = videoId, ready = status.ready)
    run(script)
  }

  fun play() = run(PLAY_SCRIPT)

  fun pause() = run(PAUSE_SCRIPT)

  /** Leaving the screen (home, app switch, screen off) pauses the video and the WebView with it. */
  fun onHostStop() {
    pause()
    webView.onPause()
  }

  /** Coming back makes the WebView live again; the video stays paused until the user plays it. */
  fun onHostStart() {
    webView.onResume()
  }

  fun clearError() {
    status = status.copy(errorCode = null)
  }

  fun release() {
    (webView.parent as? ViewGroup)?.removeView(webView)
    webView.destroy()
  }

  private fun run(script: String) {
    if (pageLoaded) webView.evaluateJavascript(script, null) else queued += script
  }

  // YouTube's IFrame player is JavaScript; the page that hosts it is the app's own bundled HTML.
  @SuppressLint("SetJavaScriptEnabled")
  private fun configure(view: WebView) {
    view.settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      mediaPlaybackRequiresUserGesture = false
      allowFileAccess = false
      allowContentAccess = false
      textZoom = FULL_TEXT_ZOOM
      setSupportMultipleWindows(true)
    }
    view.setBackgroundColor(android.graphics.Color.BLACK)
    if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
      WebViewCompat.addWebMessageListener(view, BRIDGE_NAME, setOf(playerOrigin(applicationId))) {
        _,
        message,
        _,
        isMainFrame,
        _ ->
        if (isMainFrame) message.data?.let(::parsePlayerMessage)?.let { status = status.after(it) }
      }
    }
    view.webViewClient = PlayerPageClient(applicationId, onLoaded = ::onPageLoaded, onGone = ::onRendererGone)
    view.webChromeClient = PopupCatcher(applicationId)
    // The page reads its viewport once at load, so it waits until the WebView has been laid out on screen.
    view.addOnLayoutChangeListener(
      object : View.OnLayoutChangeListener {
        override fun onLayoutChange(v: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
          if (r - l <= 0 || b - t <= 0) return
          v.removeOnLayoutChangeListener(this)
          view.loadDataWithBaseURL(playerBaseUrl(applicationId), pageHtml, "text/html", "utf-8", null)
        }
      },
    )
  }

  private fun onRendererGone() {
    val old = webView
    (old.parent as? ViewGroup)?.removeView(old)
    old.destroy()
    pageLoaded = false
    queued.clear()
    status = PlayerStatus()
    webView = WebView(context).also(::configure)
  }

  private fun onPageLoaded() {
    pageLoaded = true
    queued.forEach { webView.evaluateJavascript(it, null) }
    queued.clear()
  }

  private companion object {
    const val BRIDGE_NAME = "PlainTubeBridge"
    const val FULL_TEXT_ZOOM = 100
  }
}

/** Keeps the page in place and sends every link out of the app. */
private class PlayerPageClient(
  private val applicationId: String,
  private val onLoaded: () -> Unit,
  private val onGone: () -> Unit,
) : WebViewClient() {
  override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
    onGone()
    return true
  }

  override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
    val url = request.url.toString()
    if (linkTarget(url, applicationId) == LinkTarget.StayInPlayer) return false
    if (request.isForMainFrame) openOutside(view.context, url, applicationId)
    return true
  }

  override fun onPageFinished(view: WebView, url: String?) {
    if (url != null && linkTarget(url, applicationId) == LinkTarget.StayInPlayer) onLoaded()
  }
}

/** YouTube's logo and title open new windows; catch the address and hand it to the YouTube app or the browser. */
private class PopupCatcher(private val applicationId: String) : WebChromeClient() {
  override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
    if (!isUserGesture) return false
    val catcher = WebView(view.context)
    catcher.webViewClient =
      object : WebViewClient() {
        override fun onRenderProcessGone(popup: WebView, detail: RenderProcessGoneDetail): Boolean {
          popup.destroy()
          return true
        }

        override fun shouldOverrideUrlLoading(popup: WebView, request: WebResourceRequest): Boolean {
          openOutside(view.context, request.url.toString(), applicationId)
          popup.destroy()
          return true
        }
      }
    val transport = resultMsg.obj as WebView.WebViewTransport
    transport.webView = catcher
    resultMsg.sendToTarget()
    return true
  }
}
