package com.daniakash.plaintube.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.attribution.DevelopedWithYouTube
import com.daniakash.plaintube.components.controls.NameField
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.components.video.VideoRow
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.screens.library.CreatorRow
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.icons.LucideFolder
import com.daniakash.plaintube.ui.theme.FolderInk
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val TileShape = RoundedCornerShape(15.dp)
private const val QUERY_MAX = 80

/** What the Search screen can ask for. */
data class SearchActions(
  val onQuery: (String) -> Unit,
  val onFolder: (Long) -> Unit,
  val onCreator: (String) -> Unit,
  val onPlay: (String) -> Unit,
)

/** Searches folders, creators and video titles in the library, and never past it. */
@Composable
fun SearchScreen(
  query: String,
  results: SearchResults,
  now: Long,
  actions: SearchActions,
  modifier: Modifier = Modifier,
) {
  val colors = plainTubeColors
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp)) {
    item(key = "field") {
      Column(Modifier.padding(top = 4.dp)) {
        NameField(
          query,
          actions.onQuery,
          label = "Search your library",
          placeholder = "Creators, videos, folders",
          maxLength = QUERY_MAX,
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          "Search only looks inside your library. It never reaches past it.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.muted,
          modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
        )
      }
    }
    if (results.query.isNotEmpty() && results.isEmpty) {
      item(key = "none") {
        Text(
          "Nothing in your library matches “${results.query}”.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.muted,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp, horizontal = 10.dp),
        )
      }
    }
    items(results.folders, key = { "f-${it.folder.id}" }) { summary ->
      FolderResult(summary) { actions.onFolder(summary.folder.id) }
    }
    items(results.creators, key = { "c-${it.id}" }) { creator ->
      CreatorRow(creator, results.creatorFolders[creator.id].orEmpty(), onOpen = { actions.onCreator(creator.id) })
    }
    items(results.videos, key = { "v-${it.video.id}" }) { row ->
      VideoRow(row, now, onPlay = { actions.onPlay(row.video.id) })
    }
    if (results.videos.isNotEmpty()) {
      item(key = "attribution") {
        Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
          DevelopedWithYouTube()
        }
      }
    }
  }
}

@Composable
private fun FolderResult(summary: FolderSummary, onOpen: () -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      Modifier.size(44.dp).background(colors.folders.getValue(folderColorOf(summary.folder.color)), TileShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(LucideFolder, contentDescription = null, tint = FolderInk, modifier = Modifier.size(22.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(summary.folder.name, style = MaterialTheme.typography.labelLarge, color = colors.text)
      Text(
        "${plural(summary.creatorCount, "creator")}, ${plural(summary.videoCount, "video")}",
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
      )
    }
  }
}
