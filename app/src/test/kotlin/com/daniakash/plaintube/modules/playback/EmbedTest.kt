package com.daniakash.plaintube.modules.playback

import com.daniakash.plaintube.components.player.PlayerStatus
import com.daniakash.plaintube.components.player.after
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbedTest {
  @Test
  fun pageAddressIsTheAppIdSoTheRefererIdentifiesTheApp() {
    assertEquals("https://com.daniakash.plaintube/", playerBaseUrl("com.daniakash.plaintube"))
    assertEquals("https://com.daniakash.plaintube", playerOrigin("com.daniakash.plaintube"))
  }

  @Test
  fun onlyRealVideoIdsReachThePage() {
    assertTrue(isVideoId("jNQXAC9IVRw"))
    assertTrue(isVideoId("aqz-KE-bpKQ"))
    assertFalse(isVideoId("short"))
    assertFalse(isVideoId("abc');x()//"))
    assertNull(loadVideoScript("abc');x()//", 0, autoplay = true))
    assertEquals("loadVideo('jNQXAC9IVRw', 0, true)", loadVideoScript("jNQXAC9IVRw", -5, autoplay = true))
    assertEquals("loadVideo('jNQXAC9IVRw', 42, false)", loadVideoScript("jNQXAC9IVRw", 42, autoplay = false))
  }

  @Test
  fun playerIsSizedInDp() {
    assertEquals("fitTo(411, 231)", fitScript(411, 231))
    assertEquals("fitTo(0, 0)", fitScript(-1, -5))
  }

  @Test
  fun pageMessagesBecomeEvents() {
    assertEquals(PlayerEvent.ApiLoaded, parsePlayerMessage("api"))
    assertEquals(PlayerEvent.Ready, parsePlayerMessage("ready"))
    assertEquals(PlayerEvent.StateChanged(PlaybackState.Playing), parsePlayerMessage("state:1"))
    assertEquals(PlayerEvent.StateChanged(PlaybackState.Ended), parsePlayerMessage("state:0"))
    assertEquals(PlayerEvent.Failed(150), parsePlayerMessage("error:150"))
    assertEquals(PlayerEvent.Duration(634), parsePlayerMessage("duration:634.56"))
    assertEquals(PlayerEvent.Time(95), parsePlayerMessage("time:95"))
    assertNull(parsePlayerMessage("duration:0"))
    assertNull(parsePlayerMessage("state:9"))
    assertNull(parsePlayerMessage("anything else"))
  }

  @Test
  fun everyPlayerErrorHasAPlainReason() {
    assertEquals("This video was removed or made private.", playerErrorReason(100))
    assertEquals(playerErrorReason(101), playerErrorReason(150))
    assertEquals("YouTube didn't accept PlainTube's player for this video.", playerErrorReason(153))
    assertEquals(playerErrorReason(152), playerErrorReason(153))
    assertEquals("This video link isn't valid.", playerErrorReason(2))
    assertEquals("YouTube's player stopped with error 7.", playerErrorReason(7))
  }

  @Test
  fun statusFollowsThePlayersEvents() {
    val status =
      listOf(
          PlayerEvent.Ready,
          PlayerEvent.StateChanged(PlaybackState.Playing),
          PlayerEvent.Duration(19),
          PlayerEvent.Failed(150),
        )
        .fold(PlayerStatus(videoId = "jNQXAC9IVRw")) { s, e -> s.after(e) }
    assertEquals(
      PlayerStatus(
        "jNQXAC9IVRw",
        ready = true,
        PlaybackState.Unstarted,
        durationSec = 19,
        errorCode = 150,
        hasPlayed = true,
      ),
      status,
    )
  }
}
