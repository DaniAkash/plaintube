package com.daniakash.plaintube.modules.handoff

import org.junit.Assert.assertEquals
import org.junit.Test

class LinksTest {
  private val app = "com.daniakash.plaintube"

  @Test
  fun youTubeLinksLeaveForTheYouTubeApp() {
    listOf(
        "https://www.youtube.com/watch?v=jNQXAC9IVRw",
        "https://youtube.com/channel/UC4QobU6STFB0P71PMvOGN5A",
        "https://m.youtube.com/@jawed",
        "https://youtu.be/jNQXAC9IVRw",
        "http://www.youtube.com/",
      )
      .forEach { assertEquals(it, LinkTarget.YouTubeApp, linkTarget(it, app)) }
  }

  @Test
  fun thePlayerPageItselfStays() {
    assertEquals(LinkTarget.StayInPlayer, linkTarget("https://com.daniakash.plaintube/", app))
    assertEquals(LinkTarget.StayInPlayer, linkTarget("about:blank", app))
  }

  @Test
  fun otherWebLinksGoToTheBrowserAndEverythingElseIsBlocked() {
    assertEquals(LinkTarget.Browser, linkTarget("https://support.google.com/youtube", app))
    assertEquals(LinkTarget.Block, linkTarget("javascript:alert(1)", app))
    assertEquals(LinkTarget.Block, linkTarget("intent://scan/#Intent;end", app))
    assertEquals(LinkTarget.Block, linkTarget("not a url", app))
  }

  @Test
  fun watchUrlIsThePublicWatchPage() {
    assertEquals("https://www.youtube.com/watch?v=jNQXAC9IVRw", watchUrl("jNQXAC9IVRw"))
  }
}
