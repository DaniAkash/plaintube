package com.daniakash.plaintube.modules.handoff

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListLinkTest {
  private val zoo = "jNQXAC9IVRw"
  private val second = "dMH0bHeiRNg"

  private fun id(n: Int) = "v%09d0".format(n)

  @Test
  fun aListKeepsItsOrderAndDuplicates() {
    assertEquals(
      "https://www.youtube.com/watch_videos?video_ids=$second,$zoo,$second",
      youTubeUrl(listOf(second, zoo, second)),
    )
  }

  @Test
  fun oneVideoHasItsPlainWatchPage() {
    assertEquals("https://www.youtube.com/watch?v=$zoo", youTubeUrl(listOf(zoo)))
    assertEquals("https://www.youtube.com/watch?v=$zoo", youTubeUrl(listOf(zoo, "broken")))
    assertNull(youTubeUrl(emptyList()))
    assertNull(youTubeUrl(listOf("broken", "")))
  }

  @Test
  fun oneVideoThatCannotBeAVideoHasNoPage() {
    listOf("", "short", "twelveletter", "with space0", "$zoo&list=x", "a&list=PL12").forEach {
      assertNull(it, youTubeUrl(listOf(it)))
    }
  }

  @Test
  fun onlyWellFormedIdsGoIntoAList() {
    val bad = listOf("", "short", "aaaaaaaaaaa", "with space0", "a,b&c=d0000", "twelveletter", "$zoo&list=x")
    assertEquals(listOf(zoo, second), linkable(listOf(zoo) + bad + second))
  }

  @Test
  fun neverMoreThanYouTubeTakes() {
    val url = youTubeUrl((1..80).map(::id))!!
    assertEquals((1..50).map(::id), url.substringAfter("video_ids=").split(","))
  }
}
