package com.daniakash.plaintube.components.playlist

import com.daniakash.plaintube.modules.db.PlaylistEntity
import com.daniakash.plaintube.modules.db.PlaylistSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistHelpersTest {
  private fun summary(id: String, count: Int, watchLater: Boolean = false, named: Boolean = true) =
    PlaylistSummary(PlaylistEntity(id, id, "local", watchLater, named, position = 0), count, totalSec = null)

  @Test
  fun subtitleCountsVideosAndAddsTheKnownRunningTime() {
    assertEquals("1 video", playlistSubtitle(1, null))
    assertEquals("4 videos, 12 min", playlistSubtitle(4, 720))
    assertEquals("2 videos, 1 hr 5 min", playlistSubtitle(2, 3900))
    assertEquals("0 videos", playlistSubtitle(0, 0))
  }

  @Test
  fun anEmptyUnnamedPlaylistIsLeftOutButWatchLaterStays() {
    val shown =
      shownPlaylists(
        listOf(
          summary("WL", 0, watchLater = true, named = true),
          summary("draft", 0, named = false),
          summary("full", 2, named = false),
          summary("named", 0),
        ),
      )
    assertEquals(listOf("WL", "full", "named"), shown.map { it.playlist.id })
  }

  @Test
  fun mosaicShowsOneWholeThumbnailOrAGridOfFour() {
    assertEquals(listOf(null), mosaicSlots(emptyList()))
    assertEquals(listOf("a"), mosaicSlots(listOf("a")))
    assertEquals(listOf("a", "b", null, null), mosaicSlots(listOf("a", "b")))
    assertEquals(listOf("a", "b", "c", "d"), mosaicSlots(listOf("a", "b", "c", "d", "e")))
  }
}
