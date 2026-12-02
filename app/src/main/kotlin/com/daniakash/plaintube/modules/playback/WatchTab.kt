package com.daniakash.plaintube.modules.playback

/** The lists under the player: the queue, the channel's videos, one per folder that holds it, or where to file it. */
sealed interface WatchTab {
  data object Queue : WatchTab

  data object Channel : WatchTab

  data class Folder(val id: Long) : WatchTab

  data object NoFolder : WatchTab
}

/**
 * One opening of the watch view on [tab]. A new [count] starts the lists afresh at the top; a new [atTabs] only asks
 * for the tabs to be scrolled up to the player.
 */
data class WatchOpening(val tab: WatchTab = WatchTab.Channel, val count: Int = 0, val atTabs: Int = 0)

/**
 * The tabs to show. The queue comes first once there is one, or while its tab is the open one, then the channel, then
 * its [folders] with the [source] folder the video was opened from in front. [folders] is null until they are known.
 */
fun watchTabs(hasQueue: Boolean, selected: WatchTab, folders: List<Long>?, source: Long?): List<WatchTab> {
  val ordered = folders.orEmpty().sortedBy { if (it == source) 0 else 1 }
  return buildList {
    if (hasQueue || selected == WatchTab.Queue) add(WatchTab.Queue)
    add(WatchTab.Channel)
    addAll(ordered.map(WatchTab::Folder))
    when {
      folders == null -> if (selected !in this) add(selected)
      ordered.isEmpty() -> add(WatchTab.NoFolder)
    }
  }
}

/** The open tab among [tabs]: a folder that is gone gives way to the first folder, or to No folder. */
fun shownTab(selected: WatchTab, tabs: List<WatchTab>): WatchTab {
  if (selected in tabs) return selected
  val filed = selected is WatchTab.Folder || selected == WatchTab.NoFolder
  return tabs.firstOrNull { filed && (it is WatchTab.Folder || it == WatchTab.NoFolder) } ?: WatchTab.Channel
}

/** Where a queue's first video opens: the queue itself, or for one video its folder when it came from one. */
fun firstTab(queue: PlayQueue): WatchTab =
  when {
    queue.isQueue -> WatchTab.Queue
    queue.folderId != null -> WatchTab.Folder(queue.folderId)
    else -> WatchTab.Channel
  }
