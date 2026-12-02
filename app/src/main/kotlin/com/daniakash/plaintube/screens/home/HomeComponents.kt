package com.daniakash.plaintube.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.components.video.MoreOptionsButton
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.VideoThumb
import com.daniakash.plaintube.components.video.watchProgress
import com.daniakash.plaintube.modules.feeds.FeedStatus
import com.daniakash.plaintube.modules.feeds.StopReason
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.format.timeAgo
import com.daniakash.plaintube.ui.motion.LocalReduceMotion
import com.daniakash.plaintube.ui.motion.LocalScrollTip
import com.daniakash.plaintube.ui.motion.pressTilt
import com.daniakash.plaintube.ui.motion.scrollTip
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1
import kotlinx.coroutines.delay

private val EmptyShape = RoundedCornerShape(20.dp)
private val TitleSize = 15.sp
private val SubSize = 12.5.sp

/** What the refresh status line says, how far a running refresh has got, and whether it reports a problem. */
data class StatusLine(val text: String, val progress: Float?, val error: Boolean = false)

private const val MINUTE_MS = 60_000L
private const val MINUTES_PER_HOUR = 60
private const val HOURS_PER_DAY = 24

/** "just now", "5 min ago", "3 h ago", "2 days ago". */
fun sinceText(at: Long, now: Long): String {
  val minutes = ((now - at).coerceAtLeast(0) / MINUTE_MS).toInt()
  val hours = minutes / MINUTES_PER_HOUR
  return when {
    minutes < 1 -> "just now"
    hours < 1 -> "$minutes min ago"
    hours < HOURS_PER_DAY -> "$hours h ago"
    else -> plural(hours / HOURS_PER_DAY, "day") + " ago"
  }
}

/** The one line Home shows about checking for new videos. */
fun statusLine(status: FeedStatus, now: Long): StatusLine {
  val progress = if (status.total > 0) status.checked.toFloat() / status.total else 0f
  val count = "${status.checked} of ${status.total}"
  return when {
    status.running && status.waitingForNetwork -> StatusLine("Waiting for a connection \u00b7 $count", progress)
    status.running -> StatusLine("Checking for new videos \u00b7 $count", progress)
    status.stopped == StopReason.Refused -> StatusLine("Paused at YouTube's request", null, error = true)
    status.stopped == StopReason.Failing ->
      StatusLine("Couldn't reach YouTube. Pull down to try again.", null, error = true)
    status.updatedAt != null -> StatusLine("Updated ${sinceText(status.updatedAt, now)}", null)
    else -> StatusLine("Pull down to check for new videos", null)
  }
}

private val TrackHeight = 2.dp
private const val STATUS_TEXT_MS = 3_000L
private const val STATUS_FADE_MS = 220

/**
 * Whether the refresh status text shows now: for a moment when a check starts, when it ends and when the reader asked
 * for one ([asked] counts that), and for as long as it explains why nothing new is coming.
 */
@Composable
private fun rememberStatusTextShown(status: FeedStatus, asked: Int): Boolean {
  val explains = if (status.running) status.waitingForNetwork else status.stopped != null
  var brief by remember { mutableStateOf(false) }
  var opened by remember { mutableStateOf(false) }
  // A check starts and ends on its own, with no event handler here. What Home opens on is not news, so it is skipped.
  LaunchedEffect(status.running, explains, asked) {
    if (opened) {
      brief = true
      delay(STATUS_TEXT_MS)
      brief = false
    }
    opened = true
  }
  return brief || explains
}

/**
 * The refresh status, drawn over the top edge of the feed so that nothing ever moves for it: a thin progress line while
 * a check runs, and a line of text that fades in and out over the gap above the first heading.
 */
@Composable
fun RefreshStatusLine(status: FeedStatus, now: Long, asked: Int, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  val line = statusLine(status, now)
  val progress by animateFloatAsState(line.progress ?: 0f, label = "refresh progress")
  val fade: FiniteAnimationSpec<Float> = if (LocalReduceMotion.current) snap() else tween(STATUS_FADE_MS)
  Box(modifier.fillMaxWidth()) {
    AnimatedVisibility(rememberStatusTextShown(status, asked), enter = fadeIn(fade), exit = fadeOut(fade)) {
      Text(
        line.text,
        style = MaterialTheme.typography.bodySmall,
        color = if (line.error) colors.errFg else colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
          Modifier.fillMaxWidth()
            .background(colors.bg)
            .padding(horizontal = 14.dp, vertical = 2.dp)
            .padding(top = TrackHeight),
      )
    }
    if (line.progress != null) {
      Box(
        Modifier.fillMaxWidth()
          .height(TrackHeight)
          .background(colors.primarySoft)
          .progressSemantics(line.progress)
          .semantics { contentDescription = "Checking for new videos" },
      ) {
        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(colors.primary, CircleShape))
      }
    }
  }
}

/** A feed video at full width: its still, the creator's coin, title, and who made it when. */
@Composable
fun VideoCard(card: FeedCard, now: Long, onPlay: () -> Unit, onCreator: (() -> Unit)?, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  val title = card.title.ifBlank { "Title not loaded yet" }
  val name = card.creatorName.orEmpty()
  Column(modifier.pressTilt().fillMaxWidth()) {
    VideoThumb(
      card.id,
      ThumbQuality.High,
      durationSec = card.durationSec,
      progress = watchProgress(card.positionSec, card.durationSec),
      watched = card.watched,
      modifier =
        Modifier.scrollTip(LocalScrollTip.current).clickable(role = Role.Button, onClick = onPlay).semantics {
          contentDescription = "Play $title"
        },
    )
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      if (onCreator != null) {
        CreatorCoin(
          name.ifEmpty { "?" },
          colors.folders.getValue(folderColorOf(card.creatorColor.orEmpty())),
          modifier =
            Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onCreator).semantics {
              contentDescription = name.ifEmpty { "Channel" }
            },
        )
      }
      Column(Modifier.weight(1f).clickable(onClick = onPlay)) {
        Text(
          title,
          style = MaterialTheme.typography.labelMedium.copy(fontSize = TitleSize),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          listOf(name, timeAgo(card.publishedAt, now)).filter { it.isNotEmpty() }.joinToString(", "),
          style = MaterialTheme.typography.bodySmall.copy(fontSize = SubSize),
          color = colors.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(top = 3.dp),
        )
      }
      MoreOptionsButton(card.id, Modifier.offset(x = 6.dp, y = (-4).dp))
    }
  }
}

/** A narrow card for the pick-up row: still with a progress bar, title, creator and age. */
@Composable
fun SmallVideoCard(card: FeedCard, now: Long, onPlay: () -> Unit, modifier: Modifier = Modifier) {
  val title = card.title.ifBlank { "Title not loaded yet" }
  Column(
    modifier.pressTilt().clickable(role = Role.Button, onClickLabel = "Play $title", onClick = onPlay),
  ) {
    VideoThumb(
      card.id,
      ThumbQuality.Medium,
      durationSec = card.durationSec,
      progress = watchProgress(card.positionSec, card.durationSec),
      modifier = Modifier.scrollTip(LocalScrollTip.current),
    )
    Text(
      title,
      style = MaterialTheme.typography.labelMedium,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = 10.dp),
    )
    Text(
      listOfNotNull(card.creatorName, timeAgo(card.publishedAt, now).ifEmpty { null }).joinToString(", "),
      style = MaterialTheme.typography.bodySmall,
      color = plainTubeColors.muted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** A quiet card that explains an empty list. */
@Composable
fun EmptyNote(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  content: (@Composable () -> Unit)? = null,
) {
  val colors = plainTubeColors
  Column(
    modifier
      .fillMaxWidth()
      .shadowS1(EmptyShape, colors)
      .background(colors.surface, EmptyShape)
      .padding(horizontal = 16.dp, vertical = 22.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp), textAlign = TextAlign.Center)
    Text(
      body,
      style = MaterialTheme.typography.bodyMedium,
      color = colors.muted,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp),
    )
    if (content != null) Box(Modifier.padding(top = 14.dp)) { content() }
  }
}
