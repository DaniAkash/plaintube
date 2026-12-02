package com.daniakash.plaintube.screens.home

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.components.video.MoreOptionsButton
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.VideoThumb
import com.daniakash.plaintube.components.video.watchProgress
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.feeds.FeedStatus
import com.daniakash.plaintube.modules.feeds.StopReason
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.format.timeAgo
import com.daniakash.plaintube.ui.motion.LocalScrollTip
import com.daniakash.plaintube.ui.motion.pressTilt
import com.daniakash.plaintube.ui.motion.scrollTip
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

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
  val count = "${status.checked} of ${status.total} up to date"
  return when {
    status.running && status.waitingForNetwork -> StatusLine("Waiting for a connection \u00b7 $count", progress)
    status.running -> StatusLine("Checking for new videos \u00b7 $count", progress)
    status.stopped == StopReason.Refused -> StatusLine("Paused, YouTube asked to slow down", null, error = true)
    status.stopped == StopReason.Failing ->
      StatusLine("Couldn't reach YouTube. Pull down to try again.", null, error = true)
    status.updatedAt != null -> StatusLine("Updated ${sinceText(status.updatedAt, now)}", null)
    else -> StatusLine("Pull down to check for new videos", null)
  }
}

private val StatusHeight = 26.dp
private val TrackHeight = 2.dp

/**
 * The refresh status under the top bar: a thin progress track and one line of text. It always takes the same height, so
 * nothing below it moves when a refresh starts, progresses or ends.
 */
@Composable
fun RefreshStatusLine(status: FeedStatus, now: Long, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  val line = statusLine(status, now)
  val progress by animateFloatAsState(line.progress ?: 0f, label = "refresh progress")
  Column(modifier.fillMaxWidth().height(StatusHeight).padding(horizontal = 14.dp)) {
    Box(
      Modifier.fillMaxWidth()
        .height(TrackHeight)
        .clip(CircleShape)
        .background(if (line.progress != null) colors.primarySoft else Color.Transparent),
    ) {
      if (line.progress != null) {
        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(colors.primary, CircleShape))
      }
    }
    Text(
      line.text,
      style = MaterialTheme.typography.bodySmall,
      color = if (line.error) colors.errFg else colors.muted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = 5.dp),
    )
  }
}

private fun lead(bold: String, rest: String) = buildAnnotatedString {
  withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(bold) }
  append(" ")
  append(rest)
}

fun unsortedText(count: Int): AnnotatedString = lead("${plural(count, "creator")} still unsorted.", "File them now?")

/** A feed video at full width: its still, the creator's coin, title, and who made it when. */
@Composable
fun VideoCard(row: FeedRow, now: Long, onPlay: () -> Unit, onCreator: (() -> Unit)?, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  val video = row.video
  val title = video.title.ifBlank { "Title loads when you are online" }
  val name = row.creatorName.orEmpty()
  Column(modifier.pressTilt().fillMaxWidth()) {
    VideoThumb(
      video.id,
      ThumbQuality.High,
      durationSec = video.durationSec,
      progress = watchProgress(row.positionSec, video.durationSec),
      watched = row.watchedAt != null,
      modifier =
        Modifier.scrollTip(LocalScrollTip.current).clickable(role = Role.Button, onClick = onPlay).semantics {
          contentDescription = "Play $title"
        },
    )
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      if (onCreator != null) {
        CreatorCoin(
          name.ifEmpty { "?" },
          colors.folders.getValue(folderColorOf(row.creatorColor.orEmpty())),
          modifier =
            Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onCreator).semantics {
              contentDescription = name.ifEmpty { "Creator" }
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
          listOf(name, timeAgo(video.publishedAt, now)).filter { it.isNotEmpty() }.joinToString(", "),
          style = MaterialTheme.typography.bodySmall.copy(fontSize = SubSize),
          color = colors.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(top = 3.dp),
        )
      }
      MoreOptionsButton(video.id, Modifier.offset(x = 6.dp, y = (-4).dp))
    }
  }
}

/** A narrow card for the pick-up row: still with a progress bar, title, creator and age. */
@Composable
fun SmallVideoCard(row: FeedRow, now: Long, onPlay: () -> Unit, modifier: Modifier = Modifier) {
  val video = row.video
  val title = video.title.ifBlank { "Title loads when you are online" }
  Column(
    modifier.pressTilt().clickable(role = Role.Button, onClickLabel = "Play $title", onClick = onPlay),
  ) {
    VideoThumb(
      video.id,
      ThumbQuality.Medium,
      durationSec = video.durationSec,
      progress = watchProgress(row.positionSec, video.durationSec),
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
      listOfNotNull(row.creatorName, timeAgo(video.publishedAt, now).ifEmpty { null }).joinToString(", "),
      style = MaterialTheme.typography.bodySmall,
      color = plainTubeColors.muted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** A quiet card that explains an empty list. */
@Composable
fun EmptyNote(title: String, body: String, modifier: Modifier = Modifier) {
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
  }
}
