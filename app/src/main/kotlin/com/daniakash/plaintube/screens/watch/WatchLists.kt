package com.daniakash.plaintube.screens.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.feedback.EmptyNote
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.components.player.ClearQueueKey
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.WatchTab
import com.daniakash.plaintube.ui.icons.LucideListPlay
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val HeldShape = RoundedCornerShape(16.dp)
private val Side = Modifier.padding(horizontal = 14.dp)

/** The open tab's list, as items of the watch view's one scrolling column. */
internal fun LazyListScope.tabPanel(
  queue: PlayQueue,
  data: WatchData,
  rows: List<FeedRow>?,
  now: Long,
  actions: WatchActions,
) {
  when (val tab = data.tab) {
    WatchTab.Queue -> queuePanel(queue, data, rows, actions)
    WatchTab.NoFolder -> {
      heldNote(data)
      item(key = "nofolder") { NotInAFolder(data, actions, Side.padding(top = 8.dp)) }
    }
    else -> {
      heldNote(data)
      val folder = tab as? WatchTab.Folder
      if (folder != null) {
        item(key = "queuefolder") {
          Key(
            "Queue folder",
            onClick = { actions.onQueueFolder(folder.id) },
            size = KeySize.Small,
            icon = LucideListPlay,
            modifier = Side.padding(top = 8.dp),
          )
        }
      }
      // The tab is part of the key: a video that is in two tabs must not carry the scroll position from one to the
      // other.
      items(rows.orEmpty(), key = { "$tab ${it.video.id}" }) { row ->
        MoreItem(
          row,
          now,
          playingNow = row.video.id == queue.current,
          showCreator = folder != null,
          actions = MoreActions({ actions.onPlay(row.video.id, folder?.id) }, actions.onAdd, actions.onRemove),
          modifier = Side,
        )
      }
    }
  }
}

private fun LazyListScope.queuePanel(queue: PlayQueue, data: WatchData, rows: List<FeedRow>?, actions: WatchActions) {
  if (!queue.isQueue) {
    item(key = "emptyqueue") {
      EmptyNote("Queue is empty", "Tap + on a video to add it.", Side.padding(top = 8.dp)) {
        Key("More from ${data.source.creatorName}", onClick = { actions.onTab(WatchTab.Channel) })
      }
    }
    return
  }
  item(key = "queuetop") {
    Box(Side.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.CenterEnd) {
      ClearQueueKey(queue.ids.size, actions.onClear)
    }
  }
  val byId = rows.orEmpty().associateBy { it.video.id }
  itemsIndexed(queue.ids, key = { _, id -> "queued $id" }) { index, id ->
    QueueItem(
      id,
      byId[id],
      QueueSpot(index + 1, earlier = index < queue.index, now = index == queue.index, played = id in queue.played),
      onJump = { actions.onJump(id) },
      onRemove = { actions.onRemove(id) },
      modifier = Side,
    )
  }
}

/** Another channel's video plays while this list is being read: says which, with the way to its videos. */
private fun LazyListScope.heldNote(data: WatchData) {
  if (!data.source.held) return
  item(key = "held") {
    val colors = plainTubeColors
    Row(
      Side.fillMaxWidth()
        .padding(top = 8.dp)
        .shadowS1(HeldShape, colors)
        .background(colors.surface, HeldShape)
        .padding(start = 13.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        "Now playing ${data.current?.creatorName ?: UNKNOWN_CHANNEL}",
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Key("Show its videos", onClick = data.onFollow, size = KeySize.Small)
    }
  }
}

/** A channel that is in no folder can be filed right here; its folder's videos then take this tab's place. */
@Composable
private fun NotInAFolder(data: WatchData, actions: WatchActions, modifier: Modifier) {
  val name = data.source.creatorName
  EmptyNote("Not in a folder", "Add $name to a folder to see that folder's videos here.", modifier) {
    val creatorId = data.source.creatorId ?: return@EmptyNote
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      data.folders.forEach { summary ->
        PlainChip(
          summary.folder.name,
          selected = false,
          onClick = { actions.onFile(creatorId, summary.folder) },
          dot = plainTubeColors.folders.getValue(folderColorOf(summary.folder.color)),
        )
      }
    }
  }
}
