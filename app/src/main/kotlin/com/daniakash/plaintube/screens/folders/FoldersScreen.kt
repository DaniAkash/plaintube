package com.daniakash.plaintube.screens.folders

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.components.folder.FolderCard
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.components.scenes.ShelfFolder
import com.daniakash.plaintube.components.scenes.ShelfScene
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.screens.namefolders.folderDetail
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.icons.LucideChevronLeft
import com.daniakash.plaintube.ui.icons.LucideChevronRight
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.icons.LucideUser
import com.daniakash.plaintube.ui.motion.pressTilt
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val BannerShape = RoundedCornerShape(18.dp)

/** What the Folders tab can ask for. */
data class FoldersActions(
  val onStep: (Int) -> Unit,
  val onFeature: (Int) -> Unit,
  val thumbnailsOf: suspend (Long) -> List<String>,
  val onOpen: (Long) -> Unit,
  val onPlay: (Long) -> Unit,
  val onSort: () -> Unit,
  val onNewFolder: () -> Unit,
)

/** Every folder: one featured on the shelf with Open and Play all, the unsorted nudge, then the full grid. */
@Composable
fun FoldersScreen(
  folders: List<FolderSummary>,
  featured: Int,
  unsorted: Int,
  actions: FoldersActions,
  modifier: Modifier = Modifier,
) {
  Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
    if (folders.isEmpty()) {
      NoFolders(actions.onNewFolder)
      return@Column
    }
    Shelf(folders, featured.coerceIn(folders.indices), actions)
    if (unsorted > 0) UnsortedBanner(unsorted, actions.onSort)
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
      Text("All folders", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
      Text(plural(folders.size, "folder"), style = MaterialTheme.typography.bodySmall, color = plainTubeColors.faint)
    }
    FolderGridWithAdd(folders, actions)
    Spacer(Modifier.height(24.dp))
  }
}

@Composable
private fun Shelf(folders: List<FolderSummary>, featured: Int, actions: FoldersActions) {
  val colors = plainTubeColors
  val current = folders[featured]
  val hasPrevious = featured > 0
  val hasNext = featured < folders.lastIndex
  ShelfScene(
    folders.map {
      ShelfFolder(
        it.folder.id,
        it.folder.name,
        colors.folders.getValue(folderColorOf(it.folder.color)),
        folderDetail(it),
      )
    },
    featured,
    onIndex = actions.onFeature,
    onOpen = actions.onOpen,
    thumbnailsOf = actions.thumbnailsOf,
  )
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    PlainIconButton(LucideChevronLeft, "Previous folder", { actions.onStep(-1) }, enabled = hasPrevious)
    Column(
      Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        current.folder.name,
        style = displayStyle(weight = 700, size = 19f, lineHeight = 1.15f, tracking = 0.sp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(folderDetail(current), style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
    PlainIconButton(LucideChevronRight, "Next folder", { actions.onStep(1) }, enabled = hasNext)
  }
  Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
    Key("Open folder", { actions.onOpen(current.folder.id) }, Modifier.weight(1f), KeyStyle.Primary)
    Key(
      "Play all",
      { actions.onPlay(current.folder.id) },
      Modifier.weight(1f),
      icon = LucidePlay,
      enabled = current.videoCount > 0,
    )
  }
}

@Composable
private fun UnsortedBanner(count: Int, onSort: () -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.padding(top = 18.dp)
      .fillMaxWidth()
      .shadowS1(BannerShape, colors)
      .background(colors.surface, BannerShape)
      .clickable(role = Role.Button, onClick = onSort)
      .padding(horizontal = 13.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(LucideUser, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
    Text(
      "${plural(count, "creator")} unsorted. File them now?",
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.weight(1f),
    )
    Icon(LucideChevronRight, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
  }
}

@Composable
private fun FolderGridWithAdd(folders: List<FolderSummary>, actions: FoldersActions) {
  val colors = plainTubeColors
  val cells: List<FolderSummary?> = folders + listOf(null)
  Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
    cells.chunked(2).forEach { row ->
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        row.forEach { summary ->
          val cell = Modifier.weight(1f).pressTilt()
          if (summary == null) {
            FolderCard(
              "New folder",
              colors.surface3,
              detail = "Name it anything",
              blank = true,
              modifier = cell.clickable(role = Role.Button, onClick = actions.onNewFolder),
            )
          } else {
            FolderCard(
              summary.folder.name,
              colors.folders.getValue(folderColorOf(summary.folder.color)),
              detail = folderDetail(summary),
              modifier = cell.clickable(role = Role.Button) { actions.onOpen(summary.folder.id) },
            )
          }
        }
        if (row.size == 1) Spacer(Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun NoFolders(onNewFolder: () -> Unit) {
  Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("No folders yet", style = MaterialTheme.typography.titleSmall)
    Text(
      "Make your first one, then sort your creators into it.",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
    )
    Key("Create a folder", onClick = onNewFolder, style = KeyStyle.Primary)
  }
}
