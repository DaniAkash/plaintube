package com.daniakash.plaintube.components.folder

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.modules.db.FolderEntity
import kotlinx.coroutines.launch

/** Opens the Edit folder sheet for [folder]; deleting it calls [onDeleted] after the folder is gone. */
@Composable
fun rememberOpenEditFolder(folder: FolderEntity, onDeleted: () -> Unit): () -> Unit {
  val sheets = LocalSheets.current
  val scope = rememberCoroutineScope()
  val db = appGraph.library
  return {
    sheets.open {
      val creators by remember(db) { db.creators().observeFollowed() }.collectAsStateWithLifecycle(emptyList())
      val members by
        remember(db, folder.id) { db.folders().observeCreators(folder.id) }.collectAsStateWithLifecycle(emptyList())
      EditFolderSheet(
        name = folder.name,
        creators = creators,
        members = members.map { it.id }.toSet(),
        onToggle = { id, on ->
          scope.launch {
            if (on) db.folders().addCreators(listOf(FolderCreatorEntity(folder.id, id)))
            else db.folders().removeCreator(folder.id, id)
          }
        },
        onRename = { name -> scope.launch { db.folders().update(folder.id, name, folder.color) } },
        onDelete = {
          sheets.open {
            DeleteFolderSheet(
              folder.name,
              onKeep = sheets.close,
              onDelete = {
                sheets.close()
                scope.launch {
                  db.folders().delete(folder.id)
                  onDeleted()
                }
              },
            )
          }
        },
        onDone = sheets.close,
      )
    }
  }
}
