package com.daniakash.plaintube.components.video

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.modules.handoff.VIDEOS_PER_LINK
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val ListShape = RoundedCornerShape(16.dp)
private val ThumbShape = RoundedCornerShape(7.dp)
private val ListHeight = 232.dp

/**
 * Videos to open in YouTube in their order; [here] is the place of the one that plays, 0 when it makes no difference.
 */
data class HandoffList(val title: String, val videoIds: List<String>, val here: Int = 0)

/** Offers to open a list in YouTube; the shell provides it. */
val LocalHandoffList = staticCompositionLocalOf<(HandoffList) -> Unit> { {} }

/** What of a list is sent: from the video that plays on or everything, and which part of it when it is too long. */
data class HandoffPick(val fromHere: Boolean, val part: Int)

/** The videos [pick] leaves of the list. */
fun HandoffList.picked(pick: HandoffPick): List<String> = if (pick.fromHere) videoIds.drop(here) else videoIds

/** How many links a list of [count] videos takes. */
fun partsOf(count: Int): Int = (count + VIDEOS_PER_LINK - 1) / VIDEOS_PER_LINK

/** The videos of one part of [ids]. */
fun partOf(ids: List<String>, part: Int): List<String> = ids.drop(part * VIDEOS_PER_LINK).take(VIDEOS_PER_LINK)

/** Hands a list to the YouTube app: what to send, and the videos in order. [titles] are known by video ID. */
@Composable
fun ColumnScope.HandoffListSheet(
  list: HandoffList,
  pick: HandoffPick,
  titles: Map<String, String>,
  current: String?,
  onPick: (HandoffPick) -> Unit,
  onCancel: () -> Unit,
  onOpen: (List<String>) -> Unit,
) {
  val ids = list.picked(pick)
  val sent = partOf(ids, pick.part)
  SheetHeading(list.title, "${plural(sent.size, "video")}, in this order. PlainTube pauses.")
  if (list.here > 0) {
    Row(
      Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PlainChip("All ${list.videoIds.size}", selected = !pick.fromHere, onClick = { onPick(HandoffPick(false, 0)) })
      PlainChip(
        "From this video on, ${list.videoIds.size - list.here}",
        selected = pick.fromHere,
        onClick = { onPick(HandoffPick(true, 0)) },
      )
    }
  }
  if (ids.size > VIDEOS_PER_LINK) Parts(ids.size, pick.part) { onPick(pick.copy(part = it)) }
  Videos(sent, pick.part * VIDEOS_PER_LINK, titles, current)
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Cancel", onClick = onCancel)
    Key("Open YouTube", onClick = { onOpen(sent) }, style = KeyStyle.Primary, modifier = Modifier.weight(1f))
  }
}

@Composable
private fun Parts(count: Int, part: Int, onPart: (Int) -> Unit) {
  Text(
    "YouTube takes up to $VIDEOS_PER_LINK videos at a time. Open the next part when this one is done.",
    style = MaterialTheme.typography.bodyMedium,
    color = plainTubeColors.warn,
    modifier = Modifier.padding(top = 10.dp),
  )
  LazyRow(
    Modifier.padding(top = 8.dp).semantics { contentDescription = "Parts" },
    state = rememberLazyListState(part),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items(partsOf(count)) { i ->
      val first = i * VIDEOS_PER_LINK + 1
      val last = (first + VIDEOS_PER_LINK - 1).coerceAtMost(count)
      PlainChip("$first to $last", selected = i == part, onClick = { onPart(i) })
    }
  }
}

@Composable
private fun Videos(ids: List<String>, before: Int, titles: Map<String, String>, current: String?) {
  val colors = plainTubeColors
  LazyColumn(
    Modifier.padding(top = 10.dp)
      .fillMaxWidth()
      .heightIn(max = ListHeight)
      .border(1.dp, colors.line, ListShape)
      .semantics { contentDescription = "Videos, in order" },
    contentPadding = PaddingValues(vertical = 1.dp),
  ) {
    itemsIndexed(ids, key = { i, _ -> i }) { i, id ->
      if (i > 0) HorizontalDivider(color = colors.line)
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          "${before + i + 1}",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
          color = colors.muted,
          textAlign = TextAlign.End,
          modifier = Modifier.width(34.dp),
        )
        VideoThumb(id, ThumbQuality.Medium, shape = ThumbShape, modifier = Modifier.width(64.dp))
        Text(
          titles[id]?.ifBlank { UNKNOWN_TITLE }.orEmpty(),
          style = MaterialTheme.typography.bodyMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (id == current) {
          Text("Now", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp), color = colors.onSoft)
        }
      }
    }
  }
}
