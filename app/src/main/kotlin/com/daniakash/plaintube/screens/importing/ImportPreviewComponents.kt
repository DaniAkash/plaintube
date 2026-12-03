package com.daniakash.plaintube.screens.importing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.PlainSwitchTrack
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.modules.takeout.LeftOut
import com.daniakash.plaintube.modules.takeout.TakeoutCreator
import com.daniakash.plaintube.modules.takeout.TakeoutFile
import com.daniakash.plaintube.modules.takeout.TakeoutPlaylist
import com.daniakash.plaintube.modules.takeout.TakeoutSummary
import com.daniakash.plaintube.modules.takeout.TakeoutWatch
import com.daniakash.plaintube.modules.takeout.coinColor
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.format.timeAgo
import com.daniakash.plaintube.ui.icons.LucideListPlay
import com.daniakash.plaintube.ui.motion.PerspectiveTile
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.theme.MonoStyle
import com.daniakash.plaintube.ui.theme.StatStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1
import com.daniakash.plaintube.ui.theme.shadowS2

private val TileShape = RoundedCornerShape(18.dp)
private val TileGap = 8.dp
private val LineShape = RoundedCornerShape(11.dp)
private val TreeShape = RoundedCornerShape(16.dp)
private val ListIconShape = RoundedCornerShape(12.dp)
private const val RAW_PREVIEW = 520
private const val TILE_TILT = 5f

@Composable
fun CountTiles(summary: TakeoutSummary) {
  CountTileRows {
    CountTile(summary.creators.size, if (summary.creators.size == 1) "channel" else "channels")
    CountTile(summary.playlists.size, if (summary.playlists.size == 1) "playlist" else "playlists")
    CountTile(summary.history.size, "watched")
  }
}

/** Tiles of equal width in one row, or in more rows when large text would break a word. */
@Composable
fun CountTileRows(content: @Composable () -> Unit) {
  Layout(content, Modifier.padding(top = 14.dp)) { measurables, constraints ->
    val gap = TileGap.roundToPx()
    val width = constraints.maxWidth
    fun share(columns: Int) = (width - gap * (columns - 1)) / columns
    val widest = measurables.maxOf { it.minIntrinsicWidth(Constraints.Infinity) }
    val columns = (measurables.size downTo 2).firstOrNull { share(it) >= widest } ?: 1
    val rows =
      measurables.chunked(columns).map { row -> row.map { it.measure(Constraints.fixedWidth(share(row.size))) } }
    val heights = rows.map { row -> row.maxOf { it.height } }
    layout(width, heights.sum() + gap * (rows.size - 1)) {
      var y = 0
      rows.forEachIndexed { index, row ->
        row.forEachIndexed { column, tile -> tile.placeRelative(column * (tile.width + gap), y) }
        y += heights[index] + gap
      }
    }
  }
}

/** A number with its name under it, on a card tipped back a little. */
@Composable
fun CountTile(count: Int, label: String) {
  val colors = plainTubeColors
  Column(
    Modifier.graphicsLayer {
        rotationX = TILE_TILT
        cameraDistance = cameraDistanceFor(PerspectiveTile)
      }
      .shadowS2(TileShape, colors)
      .background(colors.surface, TileShape)
      .padding(12.dp, 11.dp),
  ) {
    Text("$count", style = StatStyle, color = colors.text)
    Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = colors.muted)
  }
}

@Composable
fun CreatorSwitch(creator: TakeoutCreator, checked: Boolean, onToggle: (String) -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth()
      .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle(creator.id) })
      .defaultMinSize(minHeight = 52.dp)
      .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CreatorCoin(creator.name, colors.folders.getValue(coinColor(creator.id)))
    Column(Modifier.weight(1f)) {
      Text(creator.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(creator.id, style = MonoStyle.copy(fontSize = 11.sp), color = colors.muted, maxLines = 1)
    }
    PlainSwitchTrack(checked)
  }
}

@Composable
fun PlaylistRow(list: TakeoutPlaylist) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(40.dp).background(colors.primarySoft, ListIconShape), contentAlignment = Alignment.Center) {
      Icon(LucideListPlay, contentDescription = null, tint = colors.onSoft, modifier = Modifier.size(20.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(list.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(
        plural(list.videoIds.size, "video") + if (list.watchLater) ", Watch later" else "",
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
      )
    }
  }
}

@Composable
fun HistoryRow(watch: TakeoutWatch, now: Long) {
  val colors = plainTubeColors
  Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
    Text(
      watch.title.ifBlank { "Untitled video" },
      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = MaterialTheme.typography.labelMedium.fontWeight),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      listOf(watch.channelName, timeAgo(watch.watchedAt, now)).filter { it.isNotBlank() }.joinToString(", "),
      style = MaterialTheme.typography.bodySmall,
      color = colors.muted,
      maxLines = 1,
    )
  }
}

@Composable
fun FileRow(file: TakeoutFile) {
  val colors = plainTubeColors
  var open by remember { mutableStateOf(false) }
  Column(Modifier.padding(vertical = 3.dp)) {
    Row(
      Modifier.fillMaxWidth()
        .shadowS1(LineShape, colors)
        .background(colors.surface, LineShape)
        .clickable(onClickLabel = if (open) "Hide contents" else "Show contents") { open = !open }
        .padding(10.dp, 8.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        file.path.split('/').takeLast(2).joinToString("/"),
        style = MonoStyle,
        color = colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Text(listOfNotNull(file.format, "${file.rows}").joinToString(", "), style = MonoStyle, color = colors.text)
    }
    if (open) {
      Text(
        file.head.take(RAW_PREVIEW),
        style = MonoStyle,
        color = colors.muted,
        softWrap = false,
        modifier =
          Modifier.padding(top = 6.dp)
            .fillMaxWidth()
            .background(colors.bg2, TreeShape)
            .border(1.dp, colors.line, TreeShape)
            .horizontalScroll(rememberScrollState())
            .padding(12.dp),
      )
    }
  }
}

@Composable
fun EmptyNote(text: String) {
  val colors = plainTubeColors
  Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = colors.muted,
    textAlign = TextAlign.Center,
    modifier =
      Modifier.fillMaxWidth()
        .shadowS1(TileShape, colors)
        .background(colors.surface, RoundedCornerShape(20.dp))
        .padding(22.dp, 16.dp),
  )
}

/** What was not imported, with a count per reason; nothing when nothing was left out. */
@Composable
fun LeftOutBox(left: LeftOut) {
  LeftOutCard(
    "Not imported",
    listOf(
      left.shorts to "Shorts",
      left.ads to "Ads",
      left.removed to "Removed videos",
      left.outside to "Channels you don't follow",
    ),
  )
}

/** A card with a [title] and each reason that counts anything; nothing when none does. */
@Composable
fun LeftOutCard(title: String, counts: List<Pair<Int, String>>) {
  val colors = plainTubeColors
  val reasons = counts.filter { it.first > 0 }
  if (reasons.isEmpty()) return
  Column(
    Modifier.padding(top = 14.dp)
      .fillMaxWidth()
      .shadowS1(TileShape, colors)
      .background(colors.surface, TileShape)
      .padding(13.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(title, style = MaterialTheme.typography.labelMedium, color = colors.text)
    reasons.forEach { (count, reason) ->
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(reason, style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.weight(1f))
        Text("$count", style = MaterialTheme.typography.labelMedium, color = colors.text)
      }
    }
  }
}
