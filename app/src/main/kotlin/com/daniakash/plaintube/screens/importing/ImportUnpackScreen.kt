package com.daniakash.plaintube.screens.importing

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.components.scenes.UNPACK_COINS
import com.daniakash.plaintube.components.scenes.UNPACK_FILES
import com.daniakash.plaintube.components.scenes.UnpackScene
import com.daniakash.plaintube.components.scenes.filesOutAt
import com.daniakash.plaintube.components.scenes.rowsLabel
import com.daniakash.plaintube.components.scenes.unpackLength
import com.daniakash.plaintube.modules.takeout.TakeoutFile
import com.daniakash.plaintube.modules.takeout.TakeoutSummary
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.motion.LocalReduceMotion
import com.daniakash.plaintube.ui.theme.MonoStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors
import kotlinx.coroutines.launch

private const val LOG_LINES = 3
private const val MS_PER_SECOND = 1000

/** The files the log lists by time [t]: each as it rises out of the box, or every file once the unpacking skips. */
fun loggedFiles(files: List<TakeoutFile>, t: Float, length: Float): List<TakeoutFile> =
  if (t >= length) files else files.take(filesOutAt(t, files.size.coerceAtMost(UNPACK_FILES)))

/** Seconds between two elapsed-realtime readings, so the unpacking picks up where it was if its page is rebuilt. */
fun secondsSince(startedAt: Long, now: Long): Float = (now - startedAt).coerceAtLeast(0L) / MS_PER_SECOND.toFloat()

/**
 * Opening the export: the Takeout box unpacks its files and creators while a log names each file. Skip the animation
 * jumps to the end and moves on; with animations off the screen starts at the end.
 */
@Composable
fun ImportUnpackScreen(summary: TakeoutSummary, onNext: () -> Unit, modifier: Modifier = Modifier) {
  val length =
    unpackLength(summary.files.size.coerceAtMost(UNPACK_FILES), summary.creators.size.coerceAtMost(UNPACK_COINS))
  val reduce = LocalReduceMotion.current
  val startedAt = rememberSaveable { SystemClock.elapsedRealtime() }
  val timeline = remember {
    Animatable(if (reduce) length else secondsSince(startedAt, SystemClock.elapsedRealtime()).coerceAtMost(length))
  }
  val scope = rememberCoroutineScope()
  LaunchedEffect(Unit) {
    val left = length - timeline.value
    timeline.animateTo(length, tween((left * MS_PER_SECOND).toInt(), easing = LinearEasing))
  }
  val done by remember { derivedStateOf { timeline.value >= length } }
  val logged by remember(summary) { derivedStateOf { loggedFiles(summary.files, timeline.value, length).size } }
  OnboardingPage(
    modifier = modifier,
    scrollable = false,
    footer = {
      Key(
        if (done) "See what we found" else "Skip the animation",
        onClick = {
          scope.launch { timeline.snapTo(length) }
          onNext()
        },
        style = KeyStyle.Primary,
        size = KeySize.Wide,
      )
    },
  ) {
    UnpackScene(
      summary.files,
      summary.creators,
      time = { timeline.value },
      modifier = Modifier.weight(1f).fillMaxWidth().heightIn(min = 120.dp),
    )
    PageTitle(if (done) plural(summary.creators.size, "creator") + " found" else "Opening your export", size = 27.sp)
    Column(
      Modifier.padding(top = 6.dp).heightIn(min = 62.dp).semantics { liveRegion = LiveRegionMode.Polite },
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      summary.files.take(logged).takeLast(LOG_LINES).forEach { FileLine(it) }
    }
  }
}

@Composable
private fun FileLine(file: TakeoutFile) {
  val colors = plainTubeColors
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      file.path.substringAfterLast('/'),
      style = MonoStyle.copy(fontWeight = FontWeight.Medium),
      color = colors.onSoft,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    Text(rowsLabel(file), style = MonoStyle, color = colors.muted)
  }
}
