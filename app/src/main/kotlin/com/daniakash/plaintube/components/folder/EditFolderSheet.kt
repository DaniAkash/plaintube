package com.daniakash.plaintube.components.folder

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.NameField
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.ui.icons.LucideCheck
import com.daniakash.plaintube.ui.icons.LucideTrash
import com.daniakash.plaintube.ui.theme.FolderColor
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val CheckShape = RoundedCornerShape(8.dp)
private val ChecklistHeight = 360.dp

/** The colour a stored colour name stands for, falling back to the first. */
fun folderColorOf(name: String): FolderColor =
  FolderColor.entries.firstOrNull { it.name == name } ?: FolderColor.Sunflower

/** Who lands in a folder, its name, and a way to delete it. Ticks save at once; the name saves on Done. */
@Composable
fun ColumnScope.EditFolderSheet(
  name: String,
  creators: List<CreatorEntity>,
  members: Set<String>,
  onToggle: (String, Boolean) -> Unit,
  onRename: (String) -> Unit,
  onDelete: () -> Unit,
  onDone: () -> Unit,
) {
  val colors = plainTubeColors
  var typed by remember { mutableStateOf(name) }
  val finish = {
    if (typed.isNotBlank() && typed.trim() != name) onRename(typed.trim())
    onDone()
  }
  Text(
    name,
    style = MaterialTheme.typography.titleLarge,
    color = colors.text,
    modifier = Modifier.semantics { heading() },
  )
  Text(
    "Choose whose videos land here. A creator can sit in more than one folder.",
    style = MaterialTheme.typography.bodyMedium,
    color = colors.muted,
    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
  )
  LazyColumn(Modifier.fillMaxWidth().heightIn(max = ChecklistHeight)) {
    items(creators, key = { it.id }) { creator -> CreatorCheck(creator, creator.id in members, onToggle) }
  }
  Text(
    "Folder name",
    style = MaterialTheme.typography.bodyMedium,
    color = colors.muted,
    modifier = Modifier.padding(top = 12.dp),
  )
  NameField(typed, { typed = it }, "Folder name", name, Modifier.fillMaxWidth().padding(top = 6.dp), onDone = finish)
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Delete", onClick = onDelete, icon = LucideTrash, modifier = Modifier.weight(1f))
    Key("Done", onClick = finish, style = KeyStyle.Primary, modifier = Modifier.weight(1f))
  }
}

@Composable
private fun CreatorCheck(creator: CreatorEntity, checked: Boolean, onToggle: (String, Boolean) -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth()
      .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle(creator.id, it) })
      .defaultMinSize(minHeight = 48.dp)
      .padding(horizontal = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CreatorCoin(creator.name, colors.folders.getValue(folderColorOf(creator.color)))
    Text(
      creator.name,
      style = MaterialTheme.typography.bodyLarge,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Box(
      Modifier.size(24.dp)
        .background(if (checked) colors.primary else colors.surface, CheckShape)
        .border(1.5.dp, if (checked) colors.primary else colors.line2, CheckShape),
      contentAlignment = Alignment.Center,
    ) {
      if (checked)
        Icon(LucideCheck, contentDescription = null, tint = colors.primaryInk, modifier = Modifier.size(15.dp))
    }
  }
}

/** Confirms deleting a folder; the creators and videos stay. */
@Composable
fun ColumnScope.DeleteFolderSheet(onKeep: () -> Unit, onDelete: () -> Unit) {
  val colors = plainTubeColors
  Text(
    "Delete this folder?",
    style = MaterialTheme.typography.titleLarge,
    color = colors.text,
    modifier = Modifier.semantics { heading() },
  )
  Text(
    "Your creators and videos stay in your library. Only the folder goes.",
    style = MaterialTheme.typography.bodyMedium,
    color = colors.muted,
    modifier = Modifier.padding(top = 4.dp),
  )
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Keep it", onClick = onKeep, modifier = Modifier.weight(1f))
    Key("Delete folder", onClick = onDelete, modifier = Modifier.weight(1f))
  }
}
