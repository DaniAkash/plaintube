package com.daniakash.plaintube.screens.restore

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
import com.daniakash.plaintube.components.onboarding.Note
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.modules.data.Backup
import com.daniakash.plaintube.modules.data.OpenedBackup
import com.daniakash.plaintube.modules.data.RestorePlan
import com.daniakash.plaintube.modules.data.SameNames
import com.daniakash.plaintube.screens.importing.EmptyNote
import com.daniakash.plaintube.screens.importing.LeftOutCard
import com.daniakash.plaintube.ui.icons.LucideChevronLeft

/** The three views of a backup before it is restored. */
enum class RestoreTab {
  Folders,
  Playlists,
  Channels,
}

/** What the review shows; [plan] is null until the file has been compared with the library. */
data class RestoreView(
  val opened: OpenedBackup,
  val plan: RestorePlan?,
  val sameNames: SameNames,
  val tab: RestoreTab,
  val restoring: Boolean,
)

/** What the review can ask for. */
data class RestoreActions(
  val onBack: () -> Unit,
  val onTab: (RestoreTab) -> Unit,
  val onSameNames: (SameNames) -> Unit,
  val onRestore: () -> Unit,
)

/** What is in the backup and what a restore would do with each part, before anything is written. */
@Composable
fun RestorePreviewScreen(view: RestoreView, actions: RestoreActions, modifier: Modifier = Modifier) {
  val nothingNew = view.plan?.changesNothing == true
  OnboardingPage(
    modifier = modifier,
    scrollable = false,
    footer = {
      Key(
        if (nothingNew) "Nothing new to add" else "Restore",
        onClick = actions.onRestore,
        style = KeyStyle.Primary,
        size = KeySize.Wide,
        enabled = view.plan != null && !nothingNew && !view.restoring,
      )
    },
  ) {
    LazyColumn(Modifier.weight(1f).fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
      reviewHeader(view, actions)
      if (view.plan != null) planRows(view.plan, view.opened.backup, view.tab)
      item { LeftOutCard("Not restored", listOf(view.opened.leftOut to "Entries PlainTube couldn't read")) }
    }
  }
}

private fun LazyListScope.reviewHeader(view: RestoreView, actions: RestoreActions) {
  item {
    PlainIconButton(LucideChevronLeft, "Back", actions.onBack)
    Spacer(Modifier.height(12.dp))
    PageTitle("Review your backup")
    PageSub(savedLine(view.opened.backup.exported), size = 14.sp)
  }
  item { BackupTiles(view.opened.backup) }
  val namesHere = view.plan?.namesHere ?: 0
  if (namesHere > 0) item { SameNamesCard(namesHere, view.sameNames, actions.onSameNames) }
  item {
    Row(
      Modifier.padding(vertical = 12.dp).horizontalScroll(rememberScrollState()).selectableGroup(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      RestoreTab.entries.forEach { PlainChip(it.name, selected = it == view.tab, onClick = { actions.onTab(it) }) }
    }
  }
}

private fun LazyListScope.planRows(plan: RestorePlan, backup: Backup, tab: RestoreTab) {
  when (tab) {
    RestoreTab.Folders -> {
      if (plan.folders.isEmpty()) item { EmptyNote("No folders in this backup.") }
      items(plan.folders) { FolderRestoreRow(it) }
    }
    RestoreTab.Playlists -> {
      if (plan.playlists.isEmpty()) item { EmptyNote("No playlists in this backup.") }
      items(plan.playlists) { PlaylistRestoreRow(it) }
    }
    RestoreTab.Channels -> {
      val new = plan.newChannels.map { it.id }.toSet()
      if (backup.creators.isEmpty()) item { EmptyNote("No channels in this backup.") }
      items(backup.creators, key = { it.id }) { ChannelRestoreRow(it, it.id in new) }
    }
  }
  val videos = backup.folders.any { it.pinned.isNotEmpty() } || backup.playlists.any { it.videos.isNotEmpty() }
  if (videos && tab != RestoreTab.Channels) {
    item { Note("Older videos may show no title. They still play.", Modifier.padding(top = 8.dp)) }
  }
}
