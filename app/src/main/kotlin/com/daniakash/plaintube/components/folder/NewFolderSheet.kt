package com.daniakash.plaintube.components.folder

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.NameField
import com.daniakash.plaintube.components.feedback.LocalSnackbars
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.modules.db.createFolder
import com.daniakash.plaintube.modules.db.nextFolderColor
import com.daniakash.plaintube.ui.theme.FolderColor
import com.daniakash.plaintube.ui.theme.plainTubeColors
import kotlinx.coroutines.launch

/** Names a new folder and picks its colour. */
@Composable
fun ColumnScope.NewFolderSheet(initial: FolderColor, onCancel: () -> Unit, onCreate: (String, FolderColor) -> Unit) {
  var name by remember { mutableStateOf("") }
  var color by remember { mutableStateOf(initial) }
  Text(
    "New folder",
    style = MaterialTheme.typography.titleLarge,
    color = plainTubeColors.text,
    modifier = Modifier.semantics { heading() },
  )
  Text(
    "Name it for how you watch, not what YouTube calls it.",
    style = MaterialTheme.typography.bodyMedium,
    color = plainTubeColors.muted,
    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
  )
  NameField(
    name,
    { name = it },
    label = "Folder name",
    placeholder = "Sunday mornings",
    modifier = Modifier.fillMaxWidth(),
    onDone = { if (name.isNotBlank()) onCreate(name.trim(), color) },
  )
  Swatches(color, onSelect = { color = it })
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Cancel", onClick = onCancel, modifier = Modifier.weight(1f))
    Key(
      "Create folder",
      onClick = { onCreate(name.trim(), color) },
      style = KeyStyle.Primary,
      enabled = name.isNotBlank(),
      modifier = Modifier.weight(1f),
    )
  }
}

/** Opens the New folder sheet; a created folder gets a snackbar with Undo, and [onCreated] its ID. */
@Composable
fun rememberOpenNewFolder(onCreated: (Long) -> Unit = {}): () -> Unit {
  val graph = appGraph
  val sheets = LocalSheets.current
  val snackbars = LocalSnackbars.current
  val scope = rememberCoroutineScope()
  return {
    scope.launch {
      val initial = nextFolderColor(graph.library.folders().count())
      sheets.open {
        NewFolderSheet(
          initial,
          onCancel = sheets.close,
          onCreate = { name, color ->
            sheets.close()
            scope.launch {
              val id = graph.library.createFolder(name, color, System.currentTimeMillis())
              onCreated(id)
              snackbars.show("$name is ready") { scope.launch { graph.library.folders().delete(id) } }
            }
          },
        )
      }
    }
  }
}
