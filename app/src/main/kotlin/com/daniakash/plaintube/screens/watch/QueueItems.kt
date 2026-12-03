package com.daniakash.plaintube.screens.watch

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.UNKNOWN_TITLE
import com.daniakash.plaintube.components.video.VideoThumb
import com.daniakash.plaintube.modules.db.FeedRow
import com.daniakash.plaintube.modules.playback.PlayQueue
import com.daniakash.plaintube.modules.playback.place
import com.daniakash.plaintube.modules.playback.resumeAt
import com.daniakash.plaintube.ui.format.duration
import com.daniakash.plaintube.ui.icons.LucideCheck
import com.daniakash.plaintube.ui.icons.LucideGripVertical
import com.daniakash.plaintube.ui.icons.LucideSkipForward
import com.daniakash.plaintube.ui.icons.LucideX
import com.daniakash.plaintube.ui.motion.LocalReduceMotion
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS2
import com.daniakash.plaintube.ui.theme.shadowS3

private val QueueThumbShape = RoundedCornerShape(10.dp)
private val NowThumbShape = RoundedCornerShape(12.dp)
private val NowCardShape = RoundedCornerShape(18.dp)
private val HeldShape = RoundedCornerShape(16.dp)
private val FoldShape = RoundedCornerShape(10.dp)
private val ButtonShape = RoundedCornerShape(12.dp)
private const val EARLIER_ALPHA = 0.45f
private const val QUEUE_TITLE_SP = 13f
private const val NOW_TITLE_SP = 14f

/** One queued video that does not play now: a tap jumps to it, a hold or its grip drags it, and the x takes it out. */
@Composable
internal fun QueueRow(block: QueueBlock.Video, panel: QueuePanel, actions: WatchActions, modifier: Modifier) {
  val colors = plainTubeColors
  val queue = panel.blocks.queue
  val id = block.id
  val row = panel.rows[id]
  val title = row?.video?.title?.ifBlank { UNKNOWN_TITLE }.orEmpty()
  val earlier = block.position < queue.index
  val held = panel.drags.drag.value?.id == id
  val state = if (earlier) earlierState(id in queue.played, row) else "Up next"
  val card =
    if (panel.drags.moves(id)) Modifier.shadowS3(HeldShape, colors).background(colors.surface, HeldShape) else Modifier
  Row(
    modifier.followsFinger(id, panel.drags).then(Side).fillMaxWidth().then(card).padding(vertical = 5.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Place(block.position, earlier, played = id in queue.played)
    Row(
      Modifier.weight(1f)
        .clickable(role = Role.Button, onClickLabel = "Play $title") { actions.onJump(id) }
        .semantics {
          stateDescription = "${queue.place(id)}, $state"
          customActions = moves(block.position, queue) { actions.onMove(id, it) }
        },
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      VideoThumb(
        id,
        ThumbQuality.Medium,
        durationSec = row?.video?.durationSec,
        shape = QueueThumbShape,
        modifier = Modifier.width(92.dp).alpha(if (earlier) EARLIER_ALPHA else 1f),
      )
      Column(Modifier.weight(1f)) {
        ItemTitle(title, QUEUE_TITLE_SP, if (earlier) colors.muted else colors.text)
        val small = MaterialTheme.typography.bodySmall
        when {
          held && earlier -> Below("Earlier, won't play", small.copy(fontWeight = FontWeight.SemiBold), colors.onSoft)
          held -> Below("Move to ${queue.place(id)}", small.copy(fontWeight = FontWeight.SemiBold), colors.onSoft)
          else -> Below(if (earlier) state else row?.creatorName.orEmpty(), small, colors.muted)
        }
      }
    }
    Row {
      Box(
        Modifier.size(width = 36.dp, height = 44.dp)
          .clip(ButtonShape)
          .clickable(role = Role.Button) { actions.onRemove(id) }
          .semantics { contentDescription = "Remove $title from queue" },
        contentAlignment = Alignment.Center,
      ) {
        Icon(LucideX, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
      }
      Box(Modifier.size(width = 32.dp, height = 44.dp), contentAlignment = Alignment.Center) {
        Icon(LucideGripVertical, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
      }
    }
  }
}

@Composable
private fun Below(text: String, style: TextStyle, color: Color) {
  Text(
    text,
    style = style,
    color = color,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.padding(top = 3.dp),
  )
}

/** The video's number, or for an earlier one whether it was played or passed over. */
@Composable
private fun Place(position: Int, earlier: Boolean, played: Boolean) {
  val colors = plainTubeColors
  Box(Modifier.defaultMinSize(minWidth = 20.dp), contentAlignment = Alignment.Center) {
    if (earlier) {
      Icon(
        if (played) LucideCheck else LucideSkipForward,
        contentDescription = null,
        tint = colors.muted,
        modifier = Modifier.size(16.dp),
      )
    } else {
      Text(
        (position + 1).toString(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
        color = colors.muted,
        textAlign = TextAlign.Center,
      )
    }
  }
}

/** Move up and Move down for screen readers, one place at a time past the video that plays. */
private fun moves(position: Int, queue: PlayQueue, onMove: (Int) -> Unit) =
  listOfNotNull(
    CustomAccessibilityAction("Move up") { true.also { onMove(position - 1) } }.takeIf { position > 0 },
    CustomAccessibilityAction("Move down") { true.also { onMove(position + 1) } }
      .takeIf { position < queue.ids.lastIndex },
  )

/** How far an earlier video got. */
fun earlierState(played: Boolean, row: FeedRow?): String {
  val stopped = resumeAt(row?.positionSec, row?.video?.durationSec)
  return if (played) "Played" else if (stopped > 0) "Stopped at ${duration(stopped)}" else "Skipped"
}

/** The video that plays, in a ringed card that cannot be dragged. */
@Composable
internal fun NowPlaying(queue: PlayQueue, playing: Boolean, row: FeedRow?, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  Column(modifier) {
    PartHeading("Now playing") {
      Text("${queue.index + 1} of ${queue.ids.size}", style = MaterialTheme.typography.bodySmall, color = colors.faint)
    }
    Row(
      Side.fillMaxWidth()
        .shadowS2(NowCardShape, colors)
        .background(colors.surface, NowCardShape)
        .border(2.5.dp, colors.primary, NowCardShape)
        .padding(10.dp)
        .semantics(mergeDescendants = true) {},
      horizontalArrangement = Arrangement.spacedBy(11.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      VideoThumb(
        queue.current,
        ThumbQuality.Medium,
        durationSec = row?.video?.durationSec,
        shape = NowThumbShape,
        modifier = Modifier.width(118.dp),
      )
      Column(Modifier.weight(1f)) {
        Row(
          Modifier.padding(bottom = 5.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (queue.ended) Icon(LucideCheck, null, Modifier.size(16.dp), tint = colors.onSoft) else PlayingBars(playing)
          Text(
            if (queue.ended) "Played" else if (playing) "Playing" else "Paused",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = colors.onSoft,
          )
        }
        ItemTitle(row?.video?.title?.ifBlank { UNKNOWN_TITLE }.orEmpty(), NOW_TITLE_SP)
        Below(row?.creatorName.orEmpty(), MaterialTheme.typography.bodySmall, colors.muted)
      }
    }
  }
}

private const val BAR_MS = 900
private const val BAR_LOW = 0.3f
private const val BAR_REST = 0.35f
private val BarStarts = listOf(0, 500, 250)

/** Three small bars that move while the video plays. */
@Composable
private fun PlayingBars(playing: Boolean) {
  val colors = plainTubeColors
  val moving = playing && !LocalReduceMotion.current
  Row(Modifier.height(11.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
    BarStarts.forEach { start ->
      val height = if (moving) movingBar(start) else remember { mutableFloatStateOf(BAR_REST) }
      Box(
        Modifier.width(3.dp)
          .fillMaxHeight()
          .graphicsLayer {
            scaleY = height.value
            transformOrigin = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)
          }
          .background(colors.onSoft),
      )
    }
  }
}

@Composable
private fun movingBar(start: Int): State<Float> =
  rememberInfiniteTransition(label = "playing bar")
    .animateFloat(
      BAR_LOW,
      1f,
      infiniteRepeatable(
        tween(BAR_MS, easing = LinearEasing),
        RepeatMode.Reverse,
        StartOffset(start, StartOffsetType.FastForward),
      ),
      label = "playing bar",
    )

/** Shows the earlier videos that are folded away, or folds them again. */
@Composable
internal fun FoldKey(folded: Int, onClick: () -> Unit) {
  Text(
    if (folded > 0) "Show $folded more" else "Show fewer",
    style = MaterialTheme.typography.labelMedium,
    color = plainTubeColors.onSoft,
    modifier = Modifier.clip(FoldShape).clickable(role = Role.Button, onClick = onClick).padding(10.dp),
  )
}
