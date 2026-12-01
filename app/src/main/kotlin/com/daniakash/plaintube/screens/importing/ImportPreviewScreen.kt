package com.daniakash.plaintube.screens.importing

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.components.controls.SwitchRow
import com.daniakash.plaintube.components.onboarding.ErrorNote
import com.daniakash.plaintube.components.onboarding.Note
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.modules.takeout.ImportDraft
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.icons.LucideChevronLeft

/** The four views of an export before it is added. */
enum class PreviewTab(val label: String) {
  Creators("Creators"),
  Playlists("Playlists"),
  History("History"),
  Files("Files"),
}

private const val HISTORY_SAMPLE = 8

/** What PlainTube found in the export; the user switches off anyone they no longer follow, then adds the rest. */
@Composable
fun ImportPreviewScreen(
  draft: ImportDraft,
  tab: PreviewTab,
  now: Long,
  adding: Boolean,
  actions: PreviewActions,
  modifier: Modifier = Modifier,
) {
  val count = draft.picked.size
  OnboardingPage(
    modifier = modifier,
    scrollable = false,
    footer = {
      Key(
        "Add ${plural(count, "creator")}",
        onClick = actions.onAdd,
        style = KeyStyle.Primary,
        size = KeySize.Wide,
        enabled = count > 0 && !adding,
      )
    },
  ) {
    LazyColumn(Modifier.weight(1f).fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
      previewHeader(draft, tab, actions)
      when (tab) {
        PreviewTab.Creators ->
          items(draft.summary.creators, key = { it.id }) { CreatorSwitch(it, it.id in draft.picked, actions.onToggle) }
        PreviewTab.Playlists -> playlistRows(draft)
        PreviewTab.History -> historyRows(draft, now, actions.onKeepHistory)
        PreviewTab.Files -> fileRows(draft)
      }
      item { LeftOutBox(draft.summary.leftOut) }
    }
  }
}

/** What the preview can ask for. */
data class PreviewActions(
  val onBack: () -> Unit,
  val onTab: (PreviewTab) -> Unit,
  val onToggle: (String) -> Unit,
  val onKeepHistory: (Boolean) -> Unit,
  val onAdd: () -> Unit,
)

private fun LazyListScope.previewHeader(draft: ImportDraft, tab: PreviewTab, actions: PreviewActions) {
  item {
    PlainIconButton(LucideChevronLeft, "Back", actions.onBack)
    Spacer(Modifier.height(12.dp))
    PageTitle("Here is what we found")
    PageSub(
      "Read from your file on this phone. Switch off anyone you no longer follow.",
      size = 14.sp,
    )
  }
  items(draft.summary.warnings) { ErrorNote(it) }
  item { CountTiles(draft.summary) }
  item {
    Row(
      Modifier.padding(vertical = 12.dp).horizontalScroll(rememberScrollState()).selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PreviewTab.entries.forEach { PlainChip(it.label, selected = it == tab, onClick = { actions.onTab(it) }) }
    }
  }
}

private fun LazyListScope.playlistRows(draft: ImportDraft) {
  val lists = draft.summary.playlists
  if (lists.isEmpty()) item { EmptyNote("No playlists in this export.") }
  items(lists, key = { it.id }) { PlaylistRow(it) }
}

private fun LazyListScope.historyRows(draft: ImportDraft, now: Long, onKeepHistory: (Boolean) -> Unit) {
  val history = draft.summary.history
  if (history.isEmpty()) {
    item { EmptyNote("No watch history in this export.") }
    return
  }
  item {
    SwitchRow(
      "Mark what I already watched",
      checked = draft.keepHistory,
      onCheckedChange = onKeepHistory,
      detail = "Kept on this phone only.",
    )
  }
  items(history.take(HISTORY_SAMPLE)) { HistoryRow(it, now) }
  if (history.size > HISTORY_SAMPLE) item { Note("and ${history.size - HISTORY_SAMPLE} more") }
}

private fun LazyListScope.fileRows(draft: ImportDraft) {
  itemsIndexed(draft.summary.files) { _, file -> FileRow(file) }
}
