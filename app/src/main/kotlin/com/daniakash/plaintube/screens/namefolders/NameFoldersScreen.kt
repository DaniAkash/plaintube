package com.daniakash.plaintube.screens.namefolders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.NameField
import com.daniakash.plaintube.components.controls.PlainChip
import com.daniakash.plaintube.components.folder.FolderCard
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.screens.importing.EmptyNote
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.icons.LucidePlus
import com.daniakash.plaintube.ui.theme.FolderColor
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** Ready-made names, offered until the user has made a folder with that name. */
val StarterFolders = listOf("Curiosity", "Making things", "Code", "Kitchen", "Film and essays", "Wind down")

/** The short line under a folder's name. */
fun folderDetail(summary: FolderSummary): String =
  "${plural(summary.creatorCount, "creator")}, ${plural(summary.videoCount, "video")}"

/** Onboarding step: make a few folders, from starters or typed names, before sorting creators into them. */
@Composable
fun NameFoldersScreen(
  folders: List<FolderSummary>,
  unsorted: Int,
  onAdd: (String) -> Unit,
  onSort: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var typed by rememberSaveable { mutableStateOf("") }
  val submit = {
    if (typed.isNotBlank()) {
      onAdd(typed.trim())
      typed = ""
    }
  }
  OnboardingPage(
    modifier = modifier,
    footer = {
      Key(
        "Sort ${plural(unsorted, "creator")}",
        onClick = onSort,
        style = KeyStyle.Primary,
        size = KeySize.Wide,
        enabled = folders.isNotEmpty(),
      )
    },
  ) {
    Spacer(Modifier.height(8.dp))
    PageTitle("Name a few folders")
    PageSub(
      "Name them for how you watch: what you want after work, or while you cook. " +
        "You can change them whenever you like.",
    )
    StarterChips(StarterFolders.filter { name -> folders.none { it.folder.name == name } }, onAdd)
    Row(
      Modifier.padding(top = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      NameField(typed, { typed = it }, "Folder name", "Or type your own", Modifier.weight(1f), onDone = submit)
      Key("Add", onClick = submit)
    }
    if (folders.isEmpty()) {
      Spacer(Modifier.height(20.dp))
      EmptyNote("Your folders will show up here.")
    } else {
      FolderGrid(folders, Modifier.padding(top = 20.dp))
    }
  }
}

@Composable
private fun StarterChips(names: List<String>, onAdd: (String) -> Unit) {
  FlowRow(
    Modifier.padding(top = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    names.forEach { name -> PlainChip(name, selected = false, onClick = { onAdd(name) }, icon = LucidePlus) }
  }
}

/** Folder cards two to a row. */
@Composable
fun FolderGrid(folders: List<FolderSummary>, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
    folders.chunked(2).forEach { row ->
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        row.forEach { summary ->
          val color = FolderColor.entries.firstOrNull { it.name == summary.folder.color } ?: FolderColor.Sunflower
          FolderCard(
            summary.folder.name,
            colors.folders.getValue(color),
            detail = folderDetail(summary),
            modifier = Modifier.weight(1f),
          )
        }
        if (row.size == 1) Spacer(Modifier.weight(1f))
      }
    }
  }
}
