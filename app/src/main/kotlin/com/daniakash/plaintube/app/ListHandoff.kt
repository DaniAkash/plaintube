package com.daniakash.plaintube.app

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.components.video.HandoffList
import com.daniakash.plaintube.components.video.HandoffListSheet
import com.daniakash.plaintube.components.video.HandoffPick
import com.daniakash.plaintube.components.video.partOf
import com.daniakash.plaintube.components.video.partsOf
import com.daniakash.plaintube.components.video.picked
import com.daniakash.plaintube.modules.handoff.linkable
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Opens the sheet that hands [list] to YouTube. It starts on what was sent last time, everything or from the video that
 * plays on, and on the part that follows the one opened last.
 */
internal fun SheetDeps.offerList(list: HandoffList) {
  val ids = linkable(list.videoIds)
  // What cannot be opened in YouTube is left out, which may move the place of the video that plays.
  val here = linkable(list.videoIds.take(list.here)).size
  if (ids.isEmpty()) return snackbars.show("None of these can be opened in YouTube", null)
  val sent = list.copy(videoIds = ids, here = here)
  scope.launch {
    val fromHere = here > 0 && settings.appSettings().first().handOverFromHere
    sheets.open { ListContent(sent, HandoffPick(fromHere, nextPart(sent, fromHere)), this@offerList) }
  }
}

/** The part of the list to open next, by what the list holds, so a changed list starts again. */
private fun SheetDeps.nextPart(list: HandoffList, fromHere: Boolean): Int =
  nextParts[list.picked(HandoffPick(fromHere, 0)).hashCode()] ?: 0

@Composable
private fun ColumnScope.ListContent(list: HandoffList, first: HandoffPick, deps: SheetDeps) {
  var pick by remember(list) { mutableStateOf(first) }
  val ids = list.picked(pick)
  val shown = partOf(ids, pick.part)
  val rows by remember(shown) { deps.library.feed().observeRows(shown) }.collectAsStateWithLifecycle(emptyList())
  HandoffListSheet(
    list,
    pick,
    rows.associate { it.video.id to it.video.title },
    current = deps.controller.now().queue?.takeIf { it.isQueue }?.current,
    onPick = { next ->
      val changed = next.fromHere != pick.fromHere
      pick = if (changed) next.copy(part = deps.nextPart(list, next.fromHere)) else next
      if (changed) deps.scope.launch { deps.settings.updateSettings { it.copy(handOverFromHere = next.fromHere) } }
    },
    onCancel = deps.sheets.close,
    onOpen = { videoIds ->
      deps.nextParts[ids.hashCode()] = (pick.part + 1) % partsOf(ids.size)
      deps.openInApp(videoIds)
    },
  )
}
