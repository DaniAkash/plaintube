package com.daniakash.plaintube.screens.library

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.icons.LucideBan
import com.daniakash.plaintube.ui.icons.LucideChevronRight
import com.daniakash.plaintube.ui.icons.LucideClock
import com.daniakash.plaintube.ui.icons.LucideDownload
import com.daniakash.plaintube.ui.icons.LucideHistory
import com.daniakash.plaintube.ui.icons.LucideInfo
import com.daniakash.plaintube.ui.icons.LucidePlus
import com.daniakash.plaintube.ui.motion.PerspectiveNote
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS2

private val CardShape = RoundedCornerShape(20.dp)
private val TileShape = RoundedCornerShape(15.dp)
private val StrikeRed = Color(0xFFE0634F)
private const val CARD_TILT = 3f
private val LeftOut = listOf("Recommendations", "Trending", "Shorts", "Autoplay spirals")

/** The Library tab: what PlainTube leaves out, what you saved, your history, re-import, and every creator A to Z. */
@Composable
fun LibraryScreen(data: LibraryData, actions: LibraryActions, modifier: Modifier = Modifier) {
  LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp)) {
    item(key = "add") {
      Key(
        "Add channel",
        onClick = actions.onAddChannel,
        icon = LucidePlus,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp),
      )
    }
    item(key = "not") { NotHere(data.followed.size) }
    item(key = "saved") { Saved(data, actions) }
    if (data.unsorted.isNotEmpty()) {
      item(key = "unsorted-head") { Section("Unsorted") { Key("Sort them", actions.onSort, size = KeySize.Small) } }
      creatorRows("u", data.unsorted, data, actions)
    }
    if (data.hidden.isNotEmpty()) {
      item(key = "hidden-head") { Section("Hidden") }
      items(data.hidden, key = { "h-${it.id}" }) { creator ->
        CreatorRow(creator, data.foldersByCreator[creator.id].orEmpty(), onOpen = { actions.onCreator(creator.id) }) {
          Key(
            "Show",
            onClick = { actions.onShow(creator) },
            size = KeySize.Small,
            modifier = Modifier.semantics { contentDescription = "Show ${creator.name} again" },
          )
        }
      }
    }
    item(key = "all-head") {
      Section("All creators") {
        Text("A to Z", style = MaterialTheme.typography.bodySmall, color = plainTubeColors.faint)
      }
    }
    creatorRows("a", data.followed, data, actions)
    items(actions.extraLinks, key = { "x-${it.first}" }) { (label, open) ->
      Tile(LucideInfo, label, "Debug builds only", open)
    }
  }
}

private fun LazyListScope.creatorRows(
  prefix: String,
  creators: List<CreatorEntity>,
  data: LibraryData,
  actions: LibraryActions,
) {
  items(creators, key = { "$prefix-${it.id}" }) { creator ->
    CreatorRow(creator, data.foldersByCreator[creator.id].orEmpty(), onOpen = { actions.onCreator(creator.id) })
  }
}

@Composable
private fun NotHere(creatorCount: Int) {
  val colors = plainTubeColors
  Column(
    Modifier.padding(top = 4.dp)
      .graphicsLayer {
        rotationX = CARD_TILT
        cameraDistance = cameraDistanceFor(PerspectiveNote)
      }
      .fillMaxWidth()
      .shadowS2(CardShape, colors)
      .background(colors.surface, CardShape)
      .padding(15.dp),
  ) {
    Text(
      "What you will not find here",
      style = displayStyle(weight = 700, size = 18f, lineHeight = 1.15f, tracking = 0.sp),
      modifier = Modifier.padding(bottom = 9.dp).semantics { heading() },
    )
    LeftOut.chunked(2).forEach { pair ->
      Row(Modifier.padding(vertical = 3.5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        pair.forEach { label ->
          Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(LucideBan, contentDescription = null, tint = StrikeRed, modifier = Modifier.size(15.dp))
            Text(
              label,
              style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.LineThrough),
              color = colors.muted,
            )
          }
        }
      }
    }
    Text(
      "Only ${plural(creatorCount, "creator")} you chose, in the folders you made.",
      style = MaterialTheme.typography.bodySmall,
      color = colors.muted,
      modifier = Modifier.padding(top = 10.dp),
    )
  }
}

@Composable
private fun Saved(data: LibraryData, actions: LibraryActions) {
  Column {
    Section("Saved")
    val wl = data.watchLater
    Tile(
      LucideClock,
      "Watch later",
      plural(wl?.videoCount ?: 0, "video") + if (wl?.playlist?.source == "takeout") ", imported from Takeout" else "",
      actions.onWatchLater,
    )
    Tile(LucideHistory, "History", "${plural(data.historyCount, "video")}, kept on this phone", actions.onHistory)
    Tile(
      LucideDownload,
      "Import a newer export",
      listOfNotNull(data.lastImportAt?.let { "Last import: ${shortDate(it)}." }, "Your folders stay as they are.")
        .joinToString(" "),
      actions.onReimport,
    )
  }
}

@Composable
private fun Section(title: String, content: (@Composable () -> Unit)? = null) {
  Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
    content?.invoke()
  }
}

@Composable
private fun Tile(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(44.dp).background(colors.primarySoft, TileShape), contentAlignment = Alignment.Center) {
      Icon(icon, contentDescription = null, tint = colors.onSoft, modifier = Modifier.size(22.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.labelLarge, color = colors.text)
      Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
    Icon(LucideChevronRight, contentDescription = null, tint = colors.faint, modifier = Modifier.size(20.dp))
  }
}

/** A followed creator with the folders they are in; tapping opens them. [content] replaces the chevron. */
@Composable
fun CreatorRow(
  creator: CreatorEntity,
  folders: List<String>,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
  content: (@Composable () -> Unit)? = null,
) {
  val colors = plainTubeColors
  Row(
    modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CreatorCoin(creator.name, colors.folders.getValue(folderColorOf(creator.color)))
    Column(Modifier.weight(1f)) {
      Text(
        creator.name,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        folders.joinToString(", ").ifEmpty { "Not in a folder yet" },
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        color = colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (content != null) {
      content()
    } else {
      Icon(LucideChevronRight, contentDescription = null, tint = colors.faint, modifier = Modifier.size(20.dp))
    }
  }
}
