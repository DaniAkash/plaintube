package com.daniakash.plaintube.components.player

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.IntRect
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * The view YouTube's player shows while its fullscreen button is on, the way to leave it, and where it sits in the
 * window once shown, in pixels.
 */
data class FullscreenView(
  val view: View,
  val exit: () -> Unit,
  val bounds: MutableState<IntRect?> = mutableStateOf(null),
)

/** Wide videos turn the window sideways in fullscreen; tall ones (Shorts) keep the [current] orientation. */
fun fullscreenOrientation(wide: Boolean, current: Int): Int =
  if (wide) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else current

/**
 * While [fullscreen] is set, its view covers the whole window with the system bars hidden, kept clear of the camera
 * cutout so YouTube's controls and captions stay on screen. Back leaves fullscreen.
 */
@Composable
fun FullscreenEffect(fullscreen: FullscreenView?, wide: Boolean) {
  val activity = LocalActivity.current as? ComponentActivity ?: return
  if (fullscreen == null) return
  val landscape by rememberUpdatedState(wide)
  DisposableEffect(activity, fullscreen) {
    val leave = showFullscreen(activity, fullscreen, landscape)
    onDispose { leave() }
  }
}

private fun showFullscreen(activity: ComponentActivity, fullscreen: FullscreenView, wide: Boolean): () -> Unit {
  val decor = activity.window.decorView as ViewGroup
  val frame = FrameLayout(activity)
  frame.setBackgroundColor(Color.BLACK)
  frame.isClickable = true
  (fullscreen.view.parent as? ViewGroup)?.removeView(fullscreen.view)
  frame.addView(fullscreen.view, FrameLayout.LayoutParams(MATCH, MATCH))
  fullscreen.view.addOnLayoutChangeListener { view, left, top, right, bottom, _, _, _, _ ->
    val at = IntArray(2).also(view::getLocationInWindow)
    fullscreen.bounds.value = IntRect(at[0], at[1], at[0] + right - left, at[1] + bottom - top)
  }
  ViewCompat.setOnApplyWindowInsetsListener(frame) { view, insets ->
    val safe = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
    view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
    WindowInsetsCompat.CONSUMED
  }
  decor.addView(frame, ViewGroup.LayoutParams(MATCH, MATCH))
  ViewCompat.requestApplyInsets(frame)
  val bars = WindowCompat.getInsetsController(activity.window, decor)
  bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
  bars.hide(WindowInsetsCompat.Type.systemBars())
  val orientation = activity.requestedOrientation
  activity.requestedOrientation = fullscreenOrientation(wide, orientation)
  val back = activity.onBackPressedDispatcher.addCallback { fullscreen.exit() }
  return {
    back.remove()
    bars.show(WindowInsetsCompat.Type.systemBars())
    activity.requestedOrientation = orientation
    frame.removeView(fullscreen.view)
    decor.removeView(frame)
  }
}

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
