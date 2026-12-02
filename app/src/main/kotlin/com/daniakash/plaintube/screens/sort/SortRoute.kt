package com.daniakash.plaintube.screens.sort

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.daniakash.plaintube.app.Navigator
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.app.rememberFinishOnboarding
import com.daniakash.plaintube.components.folder.rememberOpenNewFolder
import com.daniakash.plaintube.modules.db.FolderCreatorEntity
import com.daniakash.plaintube.ui.motion.sortFly
import com.daniakash.plaintube.ui.motion.sortSkip
import kotlinx.coroutines.launch

/** One filing this session, so Undo can take it back. */
private data class Filed(val folderId: Long, val creatorId: String)

/** The deck's motion: one card in flight at a time, aimed at a folder target or thrown aside. */
private class DeckMotion {
  val fly = Animatable(0f)
  val skip = Animatable(0f)
  val targets = mutableStateMapOf<Long, Offset>()
  var card by mutableStateOf(Offset.Zero)
  var aim by mutableStateOf(Offset.Zero)
  var nodding by mutableStateOf<Long?>(null)
  var busy by mutableStateOf(false)

  val flight: Flight
    get() = Flight(fly.value, skip.value, aim.x, aim.y)

  /** Flies the top card into [folderId] and runs [write]; the pose resets in [settle] once the next card is on top. */
  suspend fun file(folderId: Long, write: suspend () -> Unit) {
    if (busy) return
    busy = true
    aim = (targets[folderId] ?: card) - card
    nodding = folderId
    fly.animateTo(1f, sortFly())
    nodding = null
    write()
  }

  /** Throws the top card aside and runs [after]; the pose resets in [settle]. */
  suspend fun skip(after: () -> Unit) {
    if (busy) return
    busy = true
    skip.animateTo(1f, sortSkip())
    after()
  }

  /** A new card is on top: it starts at rest and takes input. */
  suspend fun settle() {
    fly.snapTo(0f)
    skip.snapTo(0f)
    busy = false
  }
}

@Composable
fun SortCreatorsRoute(nav: Navigator) {
  val db = appGraph.library
  val scope = rememberCoroutineScope()
  val haptics = LocalHapticFeedback.current
  var skipped by rememberSaveable { mutableStateOf(listOf<String>()) }
  var filed by remember { mutableStateOf(listOf<Filed>()) }
  val motion = remember { DeckMotion() }
  val finish = rememberFinishOnboarding(nav)
  val newFolder = rememberOpenNewFolder()
  val data = rememberSortData(skipped.toSet())
  val queue = data?.let { sortQueue(it.unsorted, skipped.toSet()) }.orEmpty()
  if (data == null) return
  if (queue.isEmpty()) return SortDone(data.unsorted.size, onOpenLibrary = finish)
  val top = queue.first()
  // The flight pose belongs to the card that flew; whichever card is on top next starts at rest.
  LaunchedEffect(top.id) { motion.settle() }
  val actions =
    SortActions(
      onFile = { folderId ->
        scope.launch {
          motion.file(
            folderId,
            write = {
              db.folders().addCreators(listOf(FolderCreatorEntity(folderId, top.id)))
              filed = filed + Filed(folderId, top.id)
              haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            },
          )
        }
      },
      onNewFolder = newFolder,
      onUndo = {
        val last = filed.lastOrNull()
        if (last != null && !motion.busy) {
          filed = filed.dropLast(1)
          scope.launch { db.folders().removeCreator(last.folderId, last.creatorId) }
        }
      },
      onSkip = { scope.launch { motion.skip { skipped = skipped + top.id } } },
      onFinishLater = { skipped = skipped + queue.map { it.id } },
      onTarget = { id, at -> motion.targets[id] = at },
      onCard = { motion.card = it },
    )
  val state =
    SortState(
      queue = queue,
      topVideos = data.topVideos,
      folders = data.folders,
      filed = data.followed - data.unsorted.size,
      total = data.followed,
      flight = motion.flight,
      nodding = motion.nodding,
      canUndo = filed.isNotEmpty(),
    )
  SortScreen(state, actions)
}
