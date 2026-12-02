package com.daniakash.plaintube.components.player

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import com.daniakash.plaintube.modules.pip.canOfferPip
import com.daniakash.plaintube.modules.pip.listenToPipActions
import com.daniakash.plaintube.modules.pip.pipPlan
import com.daniakash.plaintube.modules.pip.playerPipParams
import com.daniakash.plaintube.modules.pip.shortestDisplayEdgeDp
import com.daniakash.plaintube.modules.pip.windowFitsPlayer

/** True while the app shows as a picture-in-picture window. [onLeave] runs when the window expands or is closed. */
@Composable
fun rememberIsInPipMode(onLeave: () -> Unit): Boolean {
  val activity = LocalActivity.current as? ComponentActivity
  var inPip by remember(activity) { mutableStateOf(activity?.isInPictureInPictureMode == true) }
  val leave by rememberUpdatedState(onLeave)
  // Android reports the window mode through a listener on the activity.
  DisposableEffect(activity) {
    val listener =
      Consumer<PictureInPictureModeChangedInfo> { info ->
        inPip = info.isInPictureInPictureMode
        if (!inPip) leave()
      }
    activity?.addOnPictureInPictureModeChangedListener(listener)
    onDispose { activity?.removeOnPictureInPictureModeChangedListener(listener) }
  }
  return inPip
}

/**
 * With the setting on, Android 12 or later moves a playing video into a small window when the user leaves the app, with
 * play or pause and next buttons. A paused video, or the setting off, leaves the app the usual way: paused.
 */
@Composable
fun PictureInPictureEffect(controller: PlayerController, player: EmbedPlayer?, enabled: Boolean) {
  val activity = LocalActivity.current
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || activity == null) return
  val configuration = LocalConfiguration.current
  val shortestEdge = remember(activity, configuration) { shortestDisplayEdgeDp(activity) }
  val offered = remember(activity, configuration) { canOfferPip(activity) }
  if (!offered) return
  val queue = controller.queue
  // Android does not hold the window to the activity's minimum size, so a window under the floor hides the player.
  val window = LocalWindowInfo.current.containerSize
  val density = LocalDensity.current
  val fits =
    window == IntSize.Zero ||
      with(density) { windowFitsPlayer(window.width.toDp().value.toInt(), window.height.toDp().value.toInt()) }
  val plan =
    pipPlan(
      settingOn = enabled,
      shortestEdgeDp = shortestEdge,
      playing = queue != null && controller.playing,
      hasNext = queue?.hasNext == true,
      windowFits = fits,
    )
  val coveredForSize = remember { mutableStateOf(false) }
  // The window size comes from Android; the player follows it, playing on only if the window grew while still small.
  LaunchedEffect(player, fits) {
    val current = player ?: return@LaunchedEffect
    if (!fits && !coveredForSize.value) current.onCovered(true)
    if (fits && coveredForSize.value) current.onCovered(false, resume = activity.isInPictureInPictureMode)
    coveredForSize.value = !fits
  }
  val latest by rememberUpdatedState(controller)
  DisposableEffect(activity) {
    val stop =
      listenToPipActions(
        activity,
        onToggle = { latest.togglePlay() },
        onNext = { latest.queue?.takeIf { it.hasNext }?.let { latest.jump(it.index + 1) } },
      )
    onDispose { stop() }
  }
  // Android reads these when the user leaves, so they follow playback and where the player sits on screen.
  LaunchedEffect(activity, plan, player) {
    snapshotFlow { player?.windowBounds }
      .collect { bounds -> activity.setPictureInPictureParams(playerPipParams(activity, plan, bounds)) }
  }
}
