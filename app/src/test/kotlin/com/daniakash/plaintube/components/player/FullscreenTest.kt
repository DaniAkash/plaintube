package com.daniakash.plaintube.components.player

import android.content.pm.ActivityInfo
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FullscreenTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun aWideVideoFillsTheWindowSidewaysAndBackLeaves() {
    val activity = compose.activity
    val video = TextView(activity).apply { text = "YouTube fullscreen" }
    var exits = 0
    var fullscreen by mutableStateOf<FullscreenView?>(null)
    compose.setContent { FullscreenEffect(fullscreen, wide = true) }

    compose.runOnIdle { fullscreen = FullscreenView(video, exit = { exits++ }) }
    compose.runOnIdle {
      assertNotNull(video.parent)
      assertEquals(activity.window.decorView, video.parent.parent)
      assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)
      activity.onBackPressedDispatcher.onBackPressed()
      assertEquals(1, exits)
      fullscreen = null
    }
    compose.runOnIdle {
      assertNull(video.parent)
      assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
    }
  }

  @Test
  fun aTallVideoKeepsTheOrientation() {
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
      fullscreenOrientation(wide = false, current = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED),
    )
    assertEquals(
      ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
      fullscreenOrientation(wide = true, current = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED),
    )
  }
}
