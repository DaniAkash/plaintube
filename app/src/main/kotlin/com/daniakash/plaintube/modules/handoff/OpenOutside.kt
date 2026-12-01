package com.daniakash.plaintube.modules.handoff

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Opens [url] in the YouTube app when it is installed, else in the browser. */
fun openInYouTube(context: Context, url: String) {
  val app = Intent(Intent.ACTION_VIEW, url.toUri()).setPackage(YOUTUBE_PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  try {
    context.startActivity(app)
  } catch (_: ActivityNotFoundException) {
    openInBrowser(context, url)
  }
}

/** Opens [url] in whatever handles web links. */
fun openInBrowser(context: Context, url: String) {
  val view =
    Intent(Intent.ACTION_VIEW, url.toUri())
      .addCategory(Intent.CATEGORY_BROWSABLE)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  try {
    context.startActivity(view)
  } catch (_: ActivityNotFoundException) {
    // Nothing on the device opens web links; there is nowhere to send the user.
  }
}

/** Follows a link from the player page to where [linkTarget] says it belongs. */
fun openOutside(context: Context, url: String, applicationId: String = context.packageName) {
  when (linkTarget(url, applicationId)) {
    LinkTarget.YouTubeApp -> openInYouTube(context, url)
    LinkTarget.Browser -> openInBrowser(context, url)
    LinkTarget.StayInPlayer,
    LinkTarget.Block -> Unit
  }
}
