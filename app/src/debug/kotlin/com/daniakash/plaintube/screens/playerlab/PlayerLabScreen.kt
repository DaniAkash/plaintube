package com.daniakash.plaintube.screens.playerlab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DELAYED_START_MS = 5_000L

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
  val scope = rememberCoroutineScope()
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
    Modifier.fillMaxSize().verticalScroll(rememberScrollState(), overscrollEffect = null).padding(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    PlayerSurface(player)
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
      Key(
        "Start Big Buck Bunny in 5 s",
        onClick = {
          scope.launch {
            delay(DELAYED_START_MS)
            player.load("aqz-KE-bpKQ")
          }
        },
        size = KeySize.Small,
      )
      Key(
        "Cover with a sheet",
        onClick = {
          sheets.open {
            Text("A sheet over the player", style = MaterialTheme.typography.titleLarge, color = plainTubeColors.text)
            Key("Close", onClick = sheets.close, modifier = Modifier.padding(top = 12.dp))
          }
        },
        size = KeySize.Small,
      )
    }
    Text(
      "The page claims the app ID as its address, so YouTube gets it as the Referer.",
      style = MaterialTheme.typography.bodySmall,
      color = plainTubeColors.muted,
      modifier = Modifier.padding(horizontal = 14.dp),
    )
    Spacer(Modifier.height(1200.dp))
    Text(
      "Scroll back up to the player.",
      style = MaterialTheme.typography.bodySmall,
      color = plainTubeColors.muted,
      modifier = Modifier.padding(horizontal = 14.dp),
    )
  }
}
