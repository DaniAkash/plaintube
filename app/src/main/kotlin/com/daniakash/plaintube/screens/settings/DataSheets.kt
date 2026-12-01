package com.daniakash.plaintube.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.ui.icons.LucideTrash
import com.daniakash.plaintube.ui.theme.plainTubeColors

private const val DELETE_WEIGHT = 1.4f

/** Confirms deleting everything, and says plainly that YouTube's own copy of the user's data is not touched. */
@Composable
fun ColumnScope.DeleteAllSheet(onKeep: () -> Unit, onDelete: () -> Unit) {
  val colors = plainTubeColors
  Text(
    "Delete all PlainTube data?",
    style = MaterialTheme.typography.titleLarge,
    color = colors.text,
    modifier = Modifier.semantics { heading() },
  )
  Text(
    "This removes your folders, playlists, watch history and saved video details from this phone straight away. It " +
      "does not change anything stored by YouTube. To delete your YouTube history, use the YouTube app.",
    style = MaterialTheme.typography.bodyMedium,
    color = colors.muted,
    modifier = Modifier.padding(top = 4.dp),
  )
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Keep it", onClick = onKeep, modifier = Modifier.weight(1f))
    Key(
      "Delete everything",
      onClick = onDelete,
      style = KeyStyle.Primary,
      icon = LucideTrash,
      modifier = Modifier.weight(DELETE_WEIGHT),
    )
  }
}
