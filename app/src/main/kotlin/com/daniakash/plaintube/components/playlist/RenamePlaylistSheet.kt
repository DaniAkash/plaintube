package com.daniakash.plaintube.components.playlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.NameField
import com.daniakash.plaintube.modules.db.PLAYLIST_NAME_MAX
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** Gives a playlist another name. */
@Composable
fun ColumnScope.RenamePlaylistSheet(name: String, onCancel: () -> Unit, onRename: (String) -> Unit) {
  var typed by remember { mutableStateOf(name) }
  val save = { if (typed.isNotBlank()) onRename(typed.trim()) }
  Text(
    "Rename playlist",
    style = MaterialTheme.typography.titleLarge,
    color = plainTubeColors.text,
    modifier = Modifier.semantics { heading() },
  )
  NameField(
    typed,
    { typed = it },
    label = "Playlist name",
    placeholder = name,
    maxLength = PLAYLIST_NAME_MAX,
    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
    onDone = save,
  )
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Cancel", onClick = onCancel, modifier = Modifier.weight(1f))
    Key(
      "Save",
      onClick = save,
      style = KeyStyle.Primary,
      modifier = Modifier.weight(1f),
      enabled = typed.isNotBlank(),
    )
  }
}
