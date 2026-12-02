package com.daniakash.plaintube.screens.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.components.playlist.MosaicCover
import com.daniakash.plaintube.components.playlist.playlistBadge
import com.daniakash.plaintube.components.playlist.playlistSubtitle
import com.daniakash.plaintube.components.scenes.CarouselCover
import com.daniakash.plaintube.components.scenes.CoverCarousel
import com.daniakash.plaintube.modules.db.PlaylistSummary
import com.daniakash.plaintube.ui.icons.LucideChevronLeft
import com.daniakash.plaintube.ui.icons.LucideChevronRight
import com.daniakash.plaintube.ui.icons.LucidePlay
import com.daniakash.plaintube.ui.icons.LucidePlus
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val BadgeShape = RoundedCornerShape(999.dp)

/** What the Playlists tab can ask for. */
data class PlaylistsActions(
  val onStep: (Int) -> Unit,
  val onFeature: (Int) -> Unit,
  val onOpen: (String) -> Unit,
  val onPlay: (PlaylistSummary) -> Unit,
  val onNew: () -> Unit,
)

/** Every playlist: one featured with its cover, Play and Open, then the full list with Watch later first. */
@Composable
fun PlaylistsScreen(data: PlaylistsData, featured: Int, actions: PlaylistsActions, modifier: Modifier = Modifier) {
  Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
    val list = data.playlists
    if (list.isEmpty()) {
      NoPlaylists(actions.onNew)
      return@Column
    }
    Featured(data, featured.coerceIn(list.indices), actions)
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(
        "Your playlists",
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.weight(1f).semantics { heading() },
      )
      Key("New", actions.onNew, size = KeySize.Small, icon = LucidePlus)
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      list.forEach { summary -> PlaylistRow(summary, data.covers[summary.playlist.id].orEmpty(), actions.onOpen) }
    }
    Spacer(Modifier.height(24.dp))
  }
}

@Composable
private fun Featured(data: PlaylistsData, featured: Int, actions: PlaylistsActions) {
  val colors = plainTubeColors
  val list = data.playlists
  val current = list[featured]
  val hasPrevious = featured > 0
  val hasNext = featured < list.lastIndex
  CoverCarousel(
    list.map { CarouselCover(it.playlist.id, it.playlist.name, data.covers[it.playlist.id].orEmpty(), it.videoCount) },
    featured,
    onIndex = actions.onFeature,
    onOpen = actions.onOpen,
  )
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    PlainIconButton(LucideChevronLeft, "Previous playlist", { actions.onStep(-1) }, enabled = hasPrevious)
    Column(
      Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        current.playlist.name,
        style = displayStyle(weight = 700, size = 19f, lineHeight = 1.15f, tracking = 0.sp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        playlistSubtitle(current.videoCount, current.totalSec),
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
      )
    }
    PlainIconButton(LucideChevronRight, "Next playlist", { actions.onStep(1) }, enabled = hasNext)
  }
  Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
    Key("Play", { actions.onPlay(current) }, Modifier.weight(1f), KeyStyle.Primary, icon = LucidePlay)
    Key("Open", { actions.onOpen(current.playlist.id) }, Modifier.weight(1f))
  }
}

@Composable
private fun PlaylistRow(summary: PlaylistSummary, cover: List<String>, onOpen: (String) -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(summary.playlist.id) }.padding(vertical = 9.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    MosaicCover(cover, Modifier.width(96.dp))
    Column(Modifier.weight(1f)) {
      Text(
        summary.playlist.name,
        style = MaterialTheme.typography.labelLarge,
        color = colors.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        playlistSubtitle(summary.videoCount, summary.totalSec),
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
      )
    }
    Text(
      playlistBadge(summary.playlist.source),
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
      color = colors.muted,
      modifier = Modifier.background(colors.surface2, BadgeShape).padding(horizontal = 7.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun NoPlaylists(onNew: () -> Unit) {
  Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("No playlists yet", style = MaterialTheme.typography.titleSmall)
    Text(
      "Stack a few videos and play them in any order.",
      style = MaterialTheme.typography.bodyMedium,
      color = plainTubeColors.muted,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
    )
    Key("Build a playlist", onClick = onNew, style = KeyStyle.Primary)
  }
}
