package com.daniakash.plaintube.ui.motion

import android.animation.ValueAnimator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.LifecycleResumeEffect

/** True when the system's "Remove animations" is on: scenes, tilt and timelines show their resting pose. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Whether the system has animations turned off (animator duration scale 0). */
fun animationsOff(): Boolean = !ValueAnimator.areAnimatorsEnabled()

/** Provides [LocalReduceMotion], read again on every resume because the setting can change while PlainTube is away. */
@Composable
fun ProvideReduceMotion(content: @Composable () -> Unit) {
  var reduce by remember { mutableStateOf(animationsOff()) }
  LifecycleResumeEffect(Unit) {
    reduce = animationsOff()
    onPauseOrDispose {}
  }
  CompositionLocalProvider(LocalReduceMotion provides reduce, content = content)
}
