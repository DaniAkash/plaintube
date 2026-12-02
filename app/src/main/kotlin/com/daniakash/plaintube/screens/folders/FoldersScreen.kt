package com.daniakash.plaintube.screens.folders

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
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
  val onReorder: (List<Long>) -> Unit,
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
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.Bottom) {
      Text("All folders", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
      Text(plural(folders.size, "folder"), style = MaterialTheme.typography.bodySmall, color = plainTubeColors.faint)
    }
    if (folders.size > 1) {
      Text(
        "Hold and drag to reorder",
        style = MaterialTheme.typography.bodySmall,
        color = plainTubeColors.muted,
        modifier = Modifier.padding(top = 2.dp),
      )
    }
    Spacer(Modifier.height(10.dp))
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

/** A folder being dragged: the order it would leave, and where the finger is and holds the card, in grid pixels. */
private data class FolderDrag(val id: Long, val order: List<Long>, val pointer: Offset, val grab: Offset)

/**
 * The drag in progress and where each folder cell sits in the grid, plus the latest order, folders and save callback,
 * which the drag handlers read because they outlive a recomposition.
 */
private data class GridDrag(
  val cells: MutableMap<Long, Rect>,
  val state: MutableState<FolderDrag?>,
  val order: State<List<Long>>,
  val ids: State<List<Long>>,
  val reorder: State<(List<Long>) -> Unit>,
)

/**
 * The full grid with a New folder cell at the end. Hold a folder and drag it to reorder; screen readers get Move up and
 * Move down instead. The new order shows at once and is saved when the finger lifts.
 */
@Composable
private fun FolderGridWithAdd(folders: List<FolderSummary>, actions: FoldersActions) {
  val colors = plainTubeColors
  val ids = folders.map { it.folder.id }
  val byId = folders.associateBy { it.folder.id }
  val drag = remember { mutableStateOf<FolderDrag?>(null) }
  var saved by remember { mutableStateOf<List<Long>?>(null) }
  val order = drag.value?.order ?: saved?.takeIf { it.toSet() == ids.toSet() } ?: ids
  val reorder = { next: List<Long> ->
    saved = next
    actions.onReorder(next)
  }
  val latestOrder = rememberUpdatedState(order)
  val latestIds = rememberUpdatedState(ids)
  val latestReorder = rememberUpdatedState(reorder)
  val grid = remember { GridDrag(mutableStateMapOf(), drag, latestOrder, latestIds, latestReorder) }
  val haptics = LocalHapticFeedback.current
  TwoColumnGrid {
    order.forEachIndexed { index, id ->
      val summary = byId[id] ?: return@forEachIndexed
      key(id) {
        FolderCard(
          summary.folder.name,
          colors.folders.getValue(folderColorOf(summary.folder.color)),
          detail = folderDetail(summary),
          modifier =
            Modifier.draggableFolder(id, grid) { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
              .pressTilt()
              .clickable(role = Role.Button) { actions.onOpen(id) }
              .moveActions(order, index, reorder),
        )
      }
    }
    FolderCard(
      "New folder",
      colors.surface3,
      detail = "Name it anything",
      blank = true,
      modifier = Modifier.pressTilt().clickable(role = Role.Button, onClick = actions.onNewFolder),
    )
  }
}

/** Hold to pick the folder up, drag it over another to take its place, lift to save. */
private fun Modifier.draggableFolder(id: Long, grid: GridDrag, onPickUp: () -> Unit): Modifier {
  val dragged = grid.state.value?.takeIf { it.id == id }
  return onGloballyPositioned { grid.cells[id] = Rect(it.positionInParent(), it.size.toSize()) }
    .pointerInput(id) {
      detectDragGesturesAfterLongPress(
        onDragStart = { at ->
          val cell = grid.cells[id] ?: return@detectDragGesturesAfterLongPress
          onPickUp()
          grid.state.value = FolderDrag(id, grid.order.value, cell.topLeft + at, at)
        },
        onDrag = { change, amount ->
          change.consume()
          val now = grid.state.value ?: return@detectDragGesturesAfterLongPress
          val pointer = now.pointer + amount
          val target = folderUnder(pointer, grid.cells.filterKeys { it in grid.ids.value }, id)
          val next = target?.let { movedTo(now.order, id, now.order.indexOf(it)) } ?: now.order
          grid.state.value = now.copy(order = next, pointer = pointer)
        },
        onDragEnd = {
          val done = grid.state.value
          grid.state.value = null
          if (done != null && done.order != grid.ids.value) grid.reorder.value(done.order)
        },
        onDragCancel = { grid.state.value = null },
      )
    }
    .zIndex(if (dragged != null) 1f else 0f)
    .graphicsLayer {
      val cell = grid.cells[id]
      if (dragged != null && cell != null) {
        val at = dragged.pointer - dragged.grab - cell.topLeft
        translationX = at.x
        translationY = at.y
        scaleX = DRAG_SCALE
        scaleY = DRAG_SCALE
      }
    }
}

/** Move up and Move down for screen readers, one place at a time. */
private fun Modifier.moveActions(order: List<Long>, index: Int, reorder: (List<Long>) -> Unit): Modifier = semantics {
  val id = order[index]
  customActions =
    listOfNotNull(
      CustomAccessibilityAction("Move up") { true.also { reorder(movedTo(order, id, index - 1)) } }
        .takeIf { index > 0 },
      CustomAccessibilityAction("Move down") { true.also { reorder(movedTo(order, id, index + 1)) } }
        .takeIf { index < order.lastIndex },
    )
}

private const val DRAG_SCALE = 1.05f

/** Two equal columns, rows as tall as their taller card; children keep their state when their order changes. */
@Composable
private fun TwoColumnGrid(content: @Composable () -> Unit) {
  Layout(content) { measurables, constraints ->
    val gap = 12.dp.roundToPx()
    val rowGap = 18.dp.roundToPx()
    val width = constraints.maxWidth
    val cell = (width - gap) / 2
    val rows = measurables.map { it.measure(Constraints.fixedWidth(cell)) }.chunked(2)
    val heights = rows.map { row -> row.maxOf { it.height } }
    val height = heights.sum() + rowGap * (rows.size - 1).coerceAtLeast(0)
    layout(width, height) {
      var y = 0
      rows.forEachIndexed { r, row ->
        row.forEachIndexed { c, placeable -> placeable.place(c * (cell + gap), y) }
        y += heights[r] + rowGap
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
