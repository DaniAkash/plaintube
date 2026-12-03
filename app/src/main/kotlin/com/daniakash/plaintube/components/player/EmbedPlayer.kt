package com.daniakash.plaintube.components.player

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
import androidx.compose.ui.unit.IntRect
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.daniakash.plaintube.modules.handoff.LinkTarget
import com.daniakash.plaintube.modules.handoff.linkTarget
import com.daniakash.plaintube.modules.handoff.openOutside
import com.daniakash.plaintube.modules.playback.PAUSE_SCRIPT
import com.daniakash.plaintube.modules.playback.PLAY_SCRIPT
import com.daniakash.plaintube.modules.playback.PlaybackState
import com.daniakash.plaintube.modules.playback.PlayerCommand
import com.daniakash.plaintube.modules.playback.PlayerEvent
import com.daniakash.plaintube.modules.playback.PlayerGate
import com.daniakash.plaintube.modules.playback.coveredBySheet
import com.daniakash.plaintube.modules.playback.fitScript
import com.daniakash.plaintube.modules.playback.isPlayingOrBuffering
import com.daniakash.plaintube.modules.playback.loadVideoScript
import com.daniakash.plaintube.modules.playback.parsePlayerMessage
import com.daniakash.plaintube.modules.playback.playerBaseUrl
import com.daniakash.plaintube.modules.playback.playerOrigin
import com.daniakash.plaintube.modules.playback.requestAutoplay
import com.daniakash.plaintube.modules.playback.started
import com.daniakash.plaintube.modules.playback.staysPaused
import com.daniakash.plaintube.modules.playback.stopped
import com.daniakash.plaintube.modules.playback.uncovered
import com.daniakash.plaintube.modules.playback.withVisibility

/**
 * What the app knows about YouTube's player right now. [load] counts the videos handed to it, and [hasPlayed] is true
 * once the one loaded last has played.
 */
data class PlayerStatus(
  val videoId: String? = null,
  val ready: Boolean = false,
  val playback: PlaybackState = PlaybackState.Unstarted,
  val durationSec: Int? = null,
  val errorCode: Int? = null,
  val positionSec: Int = 0,
  val load: Int = 0,
  val hasPlayed: Boolean = false,
)

/** The status once [event] has happened. */
fun PlayerStatus.after(event: PlayerEvent): PlayerStatus =
  when (event) {
    PlayerEvent.ApiLoaded -> this
    PlayerEvent.Ready -> copy(ready = true)
    is PlayerEvent.StateChanged ->
      copy(playback = event.state, hasPlayed = hasPlayed || event.state == PlaybackState.Playing)
    is PlayerEvent.Failed -> copy(errorCode = event.code, playback = PlaybackState.Unstarted)
    is PlayerEvent.Duration -> copy(durationSec = event.seconds)
    is PlayerEvent.Time -> copy(positionSec = event.seconds)
  }

/**
 * The one YouTube player: a WebView that lives as long as the activity, so it can move between screens without
 * reloading. Talks to its page through an origin-restricted message channel; never changes the player itself.
 */
class EmbedPlayer(private val context: Context) {
  private val applicationId = context.packageName
  private val pageHtml = context.assets.open("player/player.html").bufferedReader().use { it.readText() }
  private val queued = mutableListOf<String>()
  private var pageLoaded = false
  private var gate = PlayerGate()

  var status by mutableStateOf(PlayerStatus())
    private set

  /** Takes in what the page reports. */
  internal val onEvent: (PlayerEvent) -> Unit = { status = status.after(it) }

  /** True while a sheet covers the player; the surface hides it then, since nothing may draw over it. */
  var hidden by mutableStateOf(false)
    private set

  /** Where the player sits in the window, in pixels; picture-in-picture grows its window out of it. */
  var windowBounds by mutableStateOf<IntRect?>(null)
    internal set

  /** YouTube's fullscreen view while the player's fullscreen button is on. */
  var fullscreen by mutableStateOf<FullscreenView?>(null)
    private set

  /** The WebView now hosting the player; replaced if Android kills its renderer. */
  var webView: WebView by mutableStateOf(newWebView())
    private set

  /**
   * Loads [videoId]. With [autoplay] it starts as soon as it may: right away while the player is mostly on screen,
   * otherwise once it scrolls back into view.
   */
  fun load(videoId: String, startSeconds: Int = 0, autoplay: Boolean = true) {
    val (next, startNow) = if (autoplay) gate.requestAutoplay() else gate.copy(pendingPlay = false) to false
    val script = loadVideoScript(videoId, startSeconds, startNow) ?: return
    gate = next
    status = PlayerStatus(videoId = videoId, ready = status.ready, load = status.load + 1)
    exec(script)
  }

  /** The user pressed play: allowed whenever nothing hides the player. */
  fun play() {
    if (!gate.coveredBySheet) exec(PLAY_SCRIPT)
  }

  /** Pauses; for something outside the app it also stays paused when a sheet over the player closes next. */
  fun pause(forOutside: Boolean = false) {
    if (forOutside) gate = gate.staysPaused()
    exec(PAUSE_SCRIPT)
  }

  /**
   * The activity started or stopped. Stopping (home, app switch, screen off) pauses the video and the WebView with it;
   * starting makes the WebView live again but leaves the video paused until the user plays it.
   */
  fun onHostStarted(started: Boolean) {
    if (started) {
      gate = gate.started()
      webView.onResume()
    } else {
      follow(gate.stopped())
      webView.onPause()
      // A paused WebView runs no script, so the page cannot report the pause it was just told to make.
      if (status.playback.isPlayingOrBuffering) status = status.copy(playback = PlaybackState.Paused)
    }
  }

  /** Reports whether more than half the player is on screen. */
  fun onVisibilityChanged(mostlyVisible: Boolean) {
    if (mostlyVisible != gate.mostlyVisible) follow(gate.withVisibility(mostlyVisible))
  }

  /**
   * A sheet covers the player, or stops covering it. Covered, the player hides and pauses; uncovered, it shows and
   * plays on if it was playing.
   */
  fun onCovered(covered: Boolean) {
    if (covered) {
      follow(gate.coveredBySheet(playing = status.playback.isPlayingOrBuffering))
    } else {
      val (next, command) = gate.uncovered()
      gate = next
      if (command == PlayerCommand.Play) play()
    }
    hidden = gate.coveredBySheet
  }

  fun clearError() {
    status = status.copy(errorCode = null)
  }

  fun release() {
    (webView.parent as? ViewGroup)?.removeView(webView)
    webView.destroy()
  }

  private fun follow(change: Pair<PlayerGate, PlayerCommand>) {
    gate = change.first
    when (change.second) {
      PlayerCommand.Play -> play()
      PlayerCommand.Pause -> pause()
      PlayerCommand.Nothing -> Unit
    }
  }

  private fun exec(script: String) {
    if (pageLoaded) webView.evaluateJavascript(script, null) else queued += script
  }

  private fun newWebView(): WebView =
    WebView(context).also { view ->
      configurePlayerWebView(
        view,
        applicationId,
        pageHtml,
        onMessage = onEvent,
        onResize = { width, height -> exec(fitScript(width, height)) },
        onLoaded = {
          pageLoaded = true
          queued.forEach { view.evaluateJavascript(it, null) }
          queued.clear()
        },
        onFullscreen = { fullscreen = it },
        onGone = {
          fullscreen = null
          (view.parent as? ViewGroup)?.removeView(view)
          view.destroy()
          pageLoaded = false
          queued.clear()
          status = PlayerStatus(load = status.load)
          webView = newWebView()
        },
      )
    }
}

private const val BRIDGE_NAME = "PlainTubeBridge"

internal fun configurePlayerWebView(
  view: WebView,
  applicationId: String,
  pageHtml: String,
  onMessage: (PlayerEvent) -> Unit,
  onResize: (widthDp: Int, heightDp: Int) -> Unit,
  onLoaded: () -> Unit,
  onFullscreen: (FullscreenView?) -> Unit,
  onGone: () -> Unit,
) {
  applyPlayerWebConfig(view)
  view.settings.setSupportMultipleWindows(true)
  view.setBackgroundColor(android.graphics.Color.BLACK)
  if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
    WebViewCompat.addWebMessageListener(view, BRIDGE_NAME, setOf(playerOrigin(applicationId))) {
      _,
      message,
      _,
      isMainFrame,
      _ ->
      if (isMainFrame) message.data?.let(::parsePlayerMessage)?.let(onMessage)
    }
  }
  view.webViewClient = PlayerPageClient(applicationId, onLoaded = onLoaded, onGone = onGone)
  view.webChromeClient = PlayerChromeClient(applicationId, onFullscreen)
  view.addOnLayoutChangeListener { v, l, t, r, b, ol, ot, or, ob ->
    val width = r - l
    val height = b - t
    val changed = width != or - ol || height != ob - ot
    if (changed && width > 0 && height > 0) {
      val density = v.resources.displayMetrics.density
      onResize((width / density).toInt(), (height / density).toInt())
    }
  }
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

/**
 * Hands YouTube's fullscreen view to the app, which shows it over the whole window. YouTube's logo and title open new
 * windows; their address goes to the YouTube app or the browser.
 */
private class PlayerChromeClient(
  private val applicationId: String,
  private val onFullscreen: (FullscreenView?) -> Unit,
) : WebChromeClient() {
  override fun onShowCustomView(view: View, callback: CustomViewCallback) {
    onFullscreen(
      FullscreenView(
        view,
        exit = {
          callback.onCustomViewHidden()
          onFullscreen(null)
        },
      ),
    )
  }

  override fun onHideCustomView() = onFullscreen(null)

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
