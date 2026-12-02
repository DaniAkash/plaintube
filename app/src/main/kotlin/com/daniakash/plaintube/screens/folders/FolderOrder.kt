package com.daniakash.plaintube.screens.folders

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** [ids] with [id] moved to [index], clamped to the list; unchanged when [id] is not in it. */
fun movedTo(ids: List<Long>, id: Long, index: Int): List<Long> {
  if (id !in ids) return ids
  val rest = ids - id
  return rest.toMutableList().apply { add(index.coerceIn(0, rest.size), id) }
}

/** The folder whose cell holds [point], other than [dragged]; null over a gap or the dragged folder itself. */
fun folderUnder(point: Offset, cells: Map<Long, Rect>, dragged: Long): Long? =
  cells.entries.firstOrNull { (id, cell) -> id != dragged && cell.contains(point) }?.key
