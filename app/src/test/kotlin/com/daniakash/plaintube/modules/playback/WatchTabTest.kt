package com.daniakash.plaintube.modules.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class WatchTabTest {
  private val queue = WatchTab.Queue
  private val channel = WatchTab.Channel

  private fun folder(id: Long) = WatchTab.Folder(id)

  @Test
  fun theQueueComesFirstAndTheFolderYouCameFromLeadsTheFolders() {
    assertEquals(listOf(channel, folder(1), folder(2)), watchTabs(false, channel, listOf(1, 2), source = null))
    assertEquals(
      listOf(queue, channel, folder(3), folder(1), folder(2)),
      watchTabs(true, channel, listOf(1, 2, 3), source = 3),
    )
    assertEquals("an emptied queue keeps its open tab", queue, watchTabs(false, queue, listOf(1), null).first())
  }

  @Test
  fun aChannelInNoFolderGetsATabToFileItOnceThatIsKnown() {
    assertEquals(listOf(channel), watchTabs(false, channel, folders = null, source = 4))
    assertEquals("no jump while they load", listOf(channel, folder(4)), watchTabs(false, folder(4), null, source = 4))
    assertEquals(listOf(channel, WatchTab.NoFolder), watchTabs(false, channel, emptyList(), source = 4))
  }

  @Test
  fun aTabThatIsGoneGivesWayToTheNextBestOne() {
    assertEquals(folder(1), shownTab(folder(9), listOf(channel, folder(1), folder(2))))
    assertEquals(WatchTab.NoFolder, shownTab(folder(9), listOf(channel, WatchTab.NoFolder)))
    assertEquals(folder(1), shownTab(WatchTab.NoFolder, listOf(channel, folder(1))))
    assertEquals(channel, shownTab(folder(9), listOf(channel)))
    assertEquals(folder(2), shownTab(folder(2), listOf(channel, folder(1), folder(2))))
  }

  @Test
  fun aVideoOpensWhereItCameFrom() {
    assertEquals(channel, firstTab(PlayQueue(listOf("a"))))
    assertEquals(folder(5), firstTab(PlayQueue(listOf("a"), folderId = 5)))
    assertEquals(queue, firstTab(PlayQueue(listOf("a", "b"), folderId = 5)))
  }
}
