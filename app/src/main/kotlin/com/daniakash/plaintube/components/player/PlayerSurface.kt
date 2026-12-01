package com.daniakash.plaintube.components.player

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** The activity's one player, created the first time a screen needs it. */
val LocalEmbedPlayer = staticCompositionLocalOf<Lazy<EmbedPlayer>?> { null }

/**
 * The activity's player, made on first use so YouTube is not contacted until a video is wanted. It pauses whenever the
 * activity stops: home, app switch or screen off.
 */
@Composable
fun rememberEmbedPlayer(): Lazy<EmbedPlayer> {
  val context = LocalContext.current
  val player = remember(context) { lazy { EmbedPlayer(context) } }
  DisposableEffect(player) { onDispose { if (player.isInitialized()) player.value.release() } }
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (player.isInitialized()) player.value.onHostStop() }
  LifecycleEventEffect(Lifecycle.Event.ON_START) { if (player.isInitialized()) player.value.onHostStart() }
  return player
}

/** Shows the player's WebView here, moving it from wherever it was without reloading. */
@Composable
fun PlayerSurface(player: EmbedPlayer, modifier: Modifier = Modifier) {
  val view = player.webView
  key(view) {
    AndroidView(
      factory = { view.also { (it.parent as? ViewGroup)?.removeView(it) } },
      // WebView paints its background over the whole parent canvas unless clipped to its own bounds.
      modifier = modifier.clipToBounds(),
      onRelease = { (it.parent as? ViewGroup)?.removeView(it) },
    )
  }
}
