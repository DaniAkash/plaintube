package com.daniakash.plaintube.modules.pip

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.annotation.RequiresApi
import androidx.compose.ui.unit.IntRect
import androidx.core.content.ContextCompat
import com.daniakash.plaintube.R

private const val ACTION_TOGGLE = "com.daniakash.plaintube.pip.TOGGLE"
private const val ACTION_NEXT = "com.daniakash.plaintube.pip.NEXT"
private const val REQUEST_TOGGLE = 1
private const val REQUEST_NEXT = 2

/** The screen's shortest edge in dp, whatever size the app's window has right now. */
@RequiresApi(Build.VERSION_CODES.R)
fun shortestDisplayEdgeDp(activity: Activity): Float {
  val bounds = activity.windowManager.maximumWindowMetrics.bounds
  return minOf(bounds.width(), bounds.height()) / activity.resources.displayMetrics.density
}

/** Android 12 or later, a device with picture-in-picture, and a screen wide enough for a 200 dp tall window. */
fun canOfferPip(activity: Activity): Boolean =
  Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
    activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
    pipAspectFor(shortestDisplayEdgeDp(activity)) != null

/**
 * The window Android opens when the user leaves the app: its shape, where it grows from ([player], in window pixels),
 * whether it opens at all, and its play or pause and next buttons.
 */
@RequiresApi(Build.VERSION_CODES.S)
fun playerPipParams(context: Context, plan: PipPlan, player: IntRect?): PictureInPictureParams {
  val builder =
    PictureInPictureParams.Builder()
      .setAutoEnterEnabled(plan.autoEnter)
      .setSeamlessResizeEnabled(false)
      .setActions(pipActions(context, plan))
  plan.aspect?.let { aspect ->
    builder.setAspectRatio(Rational(aspect.width, aspect.height))
    player?.let {
      val hint = pipSourceHint(it, aspect)
      builder.setSourceRectHint(android.graphics.Rect(hint.left, hint.top, hint.right, hint.bottom))
    }
  }
  return builder.build()
}

private fun pipActions(context: Context, plan: PipPlan): List<RemoteAction> {
  val toggle =
    if (plan.playing) pipAction(context, R.drawable.ic_pip_pause, "Pause", ACTION_TOGGLE, REQUEST_TOGGLE)
    else pipAction(context, R.drawable.ic_pip_play, "Play", ACTION_TOGGLE, REQUEST_TOGGLE)
  toggle.isEnabled = plan.playing || plan.canPlay
  val next = pipAction(context, R.drawable.ic_pip_next, "Next video", ACTION_NEXT, REQUEST_NEXT)
  next.isEnabled = plan.hasNext
  return listOf(toggle, next)
}

private fun pipAction(context: Context, icon: Int, title: String, action: String, request: Int): RemoteAction {
  val intent = Intent(action).setPackage(context.packageName)
  val pending = PendingIntent.getBroadcast(context, request, intent, PendingIntent.FLAG_IMMUTABLE)
  return RemoteAction(Icon.createWithResource(context, icon), title, title, pending)
}

/** Hears the small window's buttons, which Android sends as broadcasts to the app only. */
private class PipActionReceiver(private val onToggle: () -> Unit, private val onNext: () -> Unit) :
  BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      ACTION_TOGGLE -> onToggle()
      ACTION_NEXT -> onNext()
    }
  }
}

/** Listens for the small window's play or pause and next buttons; returns the function that stops listening. */
fun listenToPipActions(context: Context, onToggle: () -> Unit, onNext: () -> Unit): () -> Unit {
  val receiver = PipActionReceiver(onToggle, onNext)
  val filter =
    IntentFilter().apply {
      addAction(ACTION_TOGGLE)
      addAction(ACTION_NEXT)
    }
  ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
  return { context.unregisterReceiver(receiver) }
}
