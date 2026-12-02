package com.daniakash.plaintube.components.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.sheets.Sheets
import com.daniakash.plaintube.modules.playback.playerErrorReason
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** Shown when YouTube's player reports an error: say why, and offer the YouTube app instead. */
@Composable
fun ColumnScope.CantPlaySheet(reason: String, onOpenInYouTube: () -> Unit, onClose: () -> Unit) {
  Text(
    "This video can't play here",
    style = MaterialTheme.typography.titleLarge,
    color = plainTubeColors.text,
    modifier = Modifier.semantics { heading() }.padding(bottom = 4.dp),
  )
  Text(reason, style = MaterialTheme.typography.bodyMedium, color = plainTubeColors.muted)
  Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Open in the YouTube app", onClick = onOpenInYouTube, style = KeyStyle.Primary, size = KeySize.Wide)
    Key("Close", onClick = onClose, style = KeyStyle.Ghost, size = KeySize.Wide)
  }
}

/**
 * Opens [CantPlaySheet] whenever YouTube's player reports [errorCode] for [videoId]. [onClear] runs once the sheet is
 * answered, and [onOpenInYouTube] gets the video to hand off.
 */
@Composable
fun CantPlayPrompt(
  videoId: String?,
  errorCode: Int?,
  sheets: Sheets,
  onOpenInYouTube: (String) -> Unit,
  onClear: () -> Unit,
) {
  val open by rememberUpdatedState(onOpenInYouTube)
  val clear by rememberUpdatedState(onClear)
  // The player reports errors asynchronously from its WebView; the sheet follows that external state.
  LaunchedEffect(videoId, errorCode) {
    val code = errorCode ?: return@LaunchedEffect
    sheets.open {
      CantPlaySheet(
        reason = playerErrorReason(code),
        onOpenInYouTube = {
          sheets.close()
          clear()
          if (videoId != null) open(videoId)
        },
        onClose = {
          sheets.close()
          clear()
        },
      )
    }
  }
}
