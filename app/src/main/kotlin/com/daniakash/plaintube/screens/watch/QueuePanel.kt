package com.daniakash.plaintube.screens.watch

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.feedback.EmptyNote
import com.daniakash.plaintube.components.player.ClearQueueKey
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.handoff.VIDEOS_PER_LINK
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.modules.playback.move
import com.daniakash.plaintube.ui.icons.LucideExternalLink
import com.daniakash.plaintube.ui.icons.LucideListPlus
import com.daniakash.plaintube.ui.motion.LocalReduceMotion
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

private const val SHIFT_MS = 180
private val HeadingStyle = displayStyle(weight = 700, size = 16f, lineHeight = 1.15f, tracking = 0.sp)

/**
 * What the Queue tab shows: [blocks] of the queue, in the order a drag in progress would leave it, [aheadTime] for what
 * is up next, and the rows read so far by ID.
 */
data class QueuePanel(
  val blocks: QueueBlocks,
  val playing: Boolean,
  val aheadTime: String,
  val rows: Map<String, FeedRow>,
  val drags: QueueDrags,
  val allEarlier: Boolean,
  val onAllEarlier: () -> Unit,
)

@Composable
fun rememberQueuePanel(
  queue: PlayQueue,
  playing: Boolean,
  shown: Boolean,
  memory: WatchMemory,
  onMove: (String, Int) -> Unit,
): QueuePanel {
  val folded = foldedEarlier(queue, memory.allEarlier.value)
  val latestQueue = rememberUpdatedState(queue)
  val latestFolded = rememberUpdatedState(folded)
  val latestMove = rememberUpdatedState(onMove)
  val drags = remember(memory) { QueueDrags(memory.list, latestQueue, latestFolded, latestMove) }
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val calm = LocalReduceMotion.current
  if (shown) {
    // A drag goes on by itself while the finger rests: the list scrolls under it and videos end.
    LaunchedEffect(drags, density, calm) {
      drags.run(density, calm) { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    }
    ReadQueueRows(latestQueue, memory)
  }
  val held = drags.drag.value
  val blocks =
    remember(queue, folded, held?.id, held?.target, held?.folded) {
      if (held == null) QueueBlocks(queue, folded)
      else QueueBlocks(queue.move(held.id, held.target) ?: queue, held.folded)
    }
  return QueuePanel(
    blocks,
    playing,
    if (shown) rememberAheadTime(queue) else "",
    memory.queued,
    drags,
    memory.allEarlier.value,
    onAllEarlier = { memory.allEarlier.value = !memory.allEarlier.value },
  )
}

internal fun LazyListScope.queuePanel(queue: PlayQueue, panel: QueuePanel, data: WatchData, actions: WatchActions) {
  if (!queue.isQueue) {
    item(key = "emptyqueue") {
      EmptyNote("Queue is empty", "Tap + on a video to add it.", Side.padding(top = 8.dp)) {
        Key("More from ${data.source.creatorName}", onClick = { actions.onTab(WatchTab.Channel) })
      }
    }
    return
  }
  item(key = "queuetop") { QueueKeys(queue.ids.size, actions, Side.padding(top = 8.dp)) }
  val blocks = panel.blocks
  // One call for every part, so that a row keeps its state when it changes sides of the video that plays.
  items(
    blocks.size,
    key = { i ->
      when (val block = blocks[i]) {
        is QueueBlock.Video -> rowKey(block.id)
        QueueBlock.Now -> NOW_KEY
        else -> block.toString()
      }
    },
    contentType = { i -> blocks[i]::class },
  ) { i ->
    QueuePart(blocks[i], panel, data, actions)
  }
}

@Composable
private fun QueueKeys(count: Int, actions: WatchActions, modifier: Modifier) {
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Key(
      "Open queue in YouTube",
      onClick = actions.onQueueInYouTube,
      modifier = Modifier.fillMaxWidth(),
      style = KeyStyle.Primary,
      icon = LucideExternalLink,
    )
    if (count > VIDEOS_PER_LINK) {
      Text(
        "$count videos. Opens up to $VIDEOS_PER_LINK at a time.",
        style = MaterialTheme.typography.bodySmall,
        color = plainTubeColors.warn,
      )
    }
    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Key("Save as playlist", onClick = actions.onSavePlaylist, size = KeySize.Small, icon = LucideListPlus)
      ClearQueueKey(count, actions.onClear, Modifier.padding(start = 8.dp).weight(1f, fill = false))
    }
  }
}

@Composable
private fun LazyItemScope.QueuePart(block: QueueBlock, panel: QueuePanel, data: WatchData, actions: WatchActions) {
  val queue = panel.blocks.queue
  val colors = plainTubeColors
  val held = block is QueueBlock.Video && panel.drags.moves(block.id)
  val shift = if (held || LocalReduceMotion.current) null else tween<IntOffset>(SHIFT_MS)
  val moving = Modifier.animateItem(fadeInSpec = null, placementSpec = shift, fadeOutSpec = null)
  when (block) {
    QueueBlock.EarlierHeading ->
      PartHeading("Earlier, ${queue.index}", moving) {
        if (queue.index > EARLIER_SHOWN) FoldKey(panel.blocks.folded, panel.onAllEarlier)
      }
    is QueueBlock.Video -> QueueRow(block, panel, actions, moving)
    QueueBlock.Now -> NowPlaying(queue, panel.playing, data.current, moving)
    QueueBlock.UpNextHeading ->
      PartHeading("Up next, ${queue.ids.lastIndex - queue.index}", moving) {
        Text(panel.aheadTime, style = MaterialTheme.typography.bodySmall, color = colors.faint)
      }
    QueueBlock.NothingUpNext ->
      Text(
        "Nothing up next. Add videos from the other tabs.",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
        color = colors.muted,
        modifier = moving.then(Side).padding(top = 6.dp, bottom = 10.dp),
      )
  }
}

/** A heading in the Queue tab, with something small at its end. */
@Composable
internal fun PartHeading(text: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  Row(
    modifier.then(Side).fillMaxWidth().padding(top = 14.dp, bottom = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text, style = HeadingStyle, modifier = Modifier.weight(1f).semantics { heading() })
    content()
  }
}
