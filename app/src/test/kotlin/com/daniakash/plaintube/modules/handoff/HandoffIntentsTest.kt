package com.daniakash.plaintube.modules.handoff

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HandoffIntentsTest {
  private val url = watchUrl("jNQXAC9IVRw")

  @Test
  fun theYouTubeAppGetsTheWatchPage() {
    val intent = youTubeAppIntent(url)
    assertEquals(Intent.ACTION_VIEW, intent.action)
    assertEquals("https://www.youtube.com/watch?v=jNQXAC9IVRw", intent.dataString)
    assertEquals(YOUTUBE_PACKAGE, intent.`package`)
    assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
  }

  @Test
  fun withoutTheAppAnyBrowserCanOpenIt() {
    val intent = browserIntent(url)
    assertEquals(Intent.ACTION_VIEW, intent.action)
    assertEquals(url, intent.dataString)
    assertNull(intent.`package`)
    assertTrue(intent.hasCategory(Intent.CATEGORY_BROWSABLE))
  }
}
