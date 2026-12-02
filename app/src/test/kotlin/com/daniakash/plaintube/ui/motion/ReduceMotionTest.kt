package com.daniakash.plaintube.ui.motion

import android.animation.ValueAnimator
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReduceMotionTest {
  @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

  private fun setAnimatorScale(scale: Float) {
    ValueAnimator::class.java.getMethod("setDurationScale", Float::class.javaPrimitiveType).invoke(null, scale)
  }

  @After fun restore() = setAnimatorScale(1f)

  private fun showSceneClock() {
    compose.mainClock.autoAdvance = false
    compose.setContent {
      PlainTubeTheme(darkTheme = false, useWallpaperColors = false) {
        val clock = rememberSceneClock()
        val seconds by clock.time
        Text(
          "${if (LocalReduceMotion.current) "Motion off" else "Motion on"}, ${seconds.toInt()} s",
          modifier = clock.tracking,
        )
      }
    }
    repeat(3) { compose.mainClock.advanceTimeBy(1_000) }
  }

  @Test
  fun sceneClockRunsWhileAnimationsAreOn() {
    showSceneClock()
    compose.onNodeWithText("Motion on", substring = true).assertExists()
    compose.onNodeWithText("Motion on, 0 s").assertDoesNotExist()
  }

  @Test
  fun removeAnimationsFreezesSceneClocks() {
    setAnimatorScale(0f)
    showSceneClock()
    compose.onNodeWithText("Motion off, 0 s").assertExists()
  }
}
