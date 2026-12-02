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
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import com.daniakash.plaintube.modules.pip.canOfferPip
import com.daniakash.plaintube.modules.pip.listenToPipActions
import com.daniakash.plaintube.modules.pip.pipPlan
import com.daniakash.plaintube.modules.pip.playerPipParams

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
 * With the setting on (the default), Android 12 or later moves a playing video into a small window the moment the user
 * leaves the app, with play or pause and next buttons. A paused video, or the setting off, leaves the app paused.
 */
@Composable
fun PictureInPictureEffect(controller: PlayerController, player: EmbedPlayer?, enabled: Boolean) {
  val activity = LocalActivity.current
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || activity == null) return
  val offered = remember(activity) { canOfferPip(activity) }
  if (!offered) return
  val queue = controller.queue
  val plan =
    pipPlan(settingOn = enabled, playing = queue != null && controller.playing, hasNext = queue?.hasNext == true)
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
  // Android reads these when the user leaves, so they follow playback and where the video sits: the window grows out of
  // the player, or out of the whole screen in fullscreen.
  LaunchedEffect(activity, plan, player) {
    snapshotFlow { player?.fullscreen?.bounds?.value ?: player?.windowBounds }
      .collect { bounds -> activity.setPictureInPictureParams(playerPipParams(activity, plan, bounds)) }
  }
}
