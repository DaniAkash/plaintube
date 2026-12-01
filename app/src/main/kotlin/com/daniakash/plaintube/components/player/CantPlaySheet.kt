package com.daniakash.plaintube.components.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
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
