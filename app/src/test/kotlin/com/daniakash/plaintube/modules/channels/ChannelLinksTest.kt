package com.daniakash.plaintube.modules.channels

import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelLinksTest {
  private val id = "UCabcdefghijklmnopqrstuv"

  @Test
  fun channelLinksOnAnyYouTubeHostGiveTheirId() {
    listOf(
        id,
        "  $id  ",
        "https://www.youtube.com/channel/$id",
        "https://youtube.com/channel/$id/videos",
        "http://m.youtube.com/channel/$id?si=share",
        "https://music.youtube.com/channel/$id",
        "www.youtube.com/channel/$id",
        "youtube.com/channel/$id/",
      )
      .forEach { assertEquals(it, ChannelLink.Id(id), parseChannelLink(it)) }
  }

  @Test
  fun handleLinksNeedTheChannelId() {
    listOf(
        "@SyntheticWorkshop",
        "https://www.youtube.com/@SyntheticWorkshop",
        "https://youtube.com/@SyntheticWorkshop/videos",
        "https://www.youtube.com/c/SyntheticWorkshop",
        "https://www.youtube.com/user/syntheticworkshop",
      )
      .forEach { assertEquals(it, ChannelLink.Handle, parseChannelLink(it)) }
  }

  @Test
  fun videoLinksAreNotChannels() {
    listOf(
        "https://www.youtube.com/watch?v=synthVid001",
        "https://youtu.be/synthVid001",
        "https://www.youtube.com/shorts/synthShort1",
        "https://m.youtube.com/live/synthVid001",
      )
      .forEach { assertEquals(it, ChannelLink.Video, parseChannelLink(it)) }
  }

  @Test
  fun anythingElseIsNotAChannelLink() {
    listOf(
        "",
        "hello there",
        "UCtooShort",
        "https://example.com/channel/$id",
        "https://www.youtube.com/channel/UCnotAnId",
        "https://www.youtube.com/playlist?list=PL123",
        "https://youtube.com.example.org/channel/$id",
      )
      .forEach { assertEquals(it, ChannelLink.NotAChannel, parseChannelLink(it)) }
  }
}
