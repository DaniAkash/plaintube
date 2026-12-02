package com.daniakash.plaintube.testing

import android.content.Context
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.daniakash.plaintube.components.player.EmbedPlayer
import com.daniakash.plaintube.modules.playback.PlaybackState
import com.daniakash.plaintube.modules.playback.PlayerEvent

/** The app's real player over a WebView that loads nothing; tests report what YouTube's page would. */
fun testPlayer(context: Context): Lazy<EmbedPlayer> = lazy { EmbedPlayer(context) }

/** Waits until [videoId] was handed to the player, then reports that it plays. */
fun ComposeTestRule.playerPlays(player: Lazy<EmbedPlayer>, videoId: String) {
  waitUntil(timeoutMillis = 5_000) { player.isInitialized() && player.value.status.videoId == videoId }
  playerReports(player, PlaybackState.Playing)
}

/** Reports that the loaded video is now in [state]. */
fun ComposeTestRule.playerReports(player: Lazy<EmbedPlayer>, state: PlaybackState) {
  runOnIdle { player.value.onEvent(PlayerEvent.StateChanged(state)) }
  waitForIdle()
}
