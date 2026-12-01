package com.daniakash.plaintube.screens.playerlab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.player.CantPlaySheet
import com.daniakash.plaintube.components.player.LocalEmbedPlayer
import com.daniakash.plaintube.components.player.PlayerSurface
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.modules.handoff.openInYouTube
import com.daniakash.plaintube.modules.handoff.watchUrl
import com.daniakash.plaintube.modules.playback.playerErrorReason
import com.daniakash.plaintube.ui.theme.MonoStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val Samples =
  listOf(
    "Me at the zoo" to "jNQXAC9IVRw",
    "Big Buck Bunny" to "aqz-KE-bpKQ",
    "A video that does not exist" to "xxxxxxxxxx0",
  )

/** Debug only: YouTube's player on its own, with its live status, to check playback on a device. */
@Composable
fun PlayerLabScreen() {
  val player = LocalEmbedPlayer.current?.value ?: return
  val sheets = LocalSheets.current
  val context = LocalContext.current
  val status = player.status
  // The player reports errors asynchronously from its WebView; the sheet follows that external state.
  LaunchedEffect(status.errorCode) {
    val code = status.errorCode ?: return@LaunchedEffect
    val id = status.videoId
    sheets.open {
      CantPlaySheet(
        reason = playerErrorReason(code),
        onOpenInYouTube = {
          sheets.close()
          player.clearError()
          if (id != null) openInYouTube(context, watchUrl(id))
        },
        onClose = {
          sheets.close()
          player.clearError()
        },
      )
    }
  }
  Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    PlayerSurface(player, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
    Text(
      "video ${status.videoId ?: "none"}  ready ${status.ready}  state ${status.playback}  " +
        "length ${status.durationSec ?: "?"}  error ${status.errorCode ?: "none"}",
      style = MonoStyle,
      color = plainTubeColors.muted,
      modifier = Modifier.padding(horizontal = 14.dp),
    )
    FlowRow(
      Modifier.padding(horizontal = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Samples.forEach { (label, id) -> Key(label, onClick = { player.load(id) }, size = KeySize.Small) }
      Key("Play", onClick = player::play, size = KeySize.Small)
      Key("Pause", onClick = player::pause, size = KeySize.Small)
    }
    Text(
      "The page claims the app ID as its address, so YouTube gets it as the Referer.",
      style = MaterialTheme.typography.bodySmall,
      color = plainTubeColors.muted,
      modifier = Modifier.padding(horizontal = 14.dp),
    )
  }
}
