package com.daniakash.plaintube.screens.sort

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.folder.FLAP_REST
import com.daniakash.plaintube.components.folder.FolderCard
import com.daniakash.plaintube.components.folder.TargetFolderText
import com.daniakash.plaintube.components.onboarding.OnboardingPage
import com.daniakash.plaintube.components.onboarding.PageSub
import com.daniakash.plaintube.components.onboarding.PageTitle
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.FolderSummary
import com.daniakash.plaintube.modules.db.VideoEntity
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.motion.flapNod
import com.daniakash.plaintube.ui.motion.progressFill
import com.daniakash.plaintube.ui.theme.FolderColor
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val BarShape = RoundedCornerShape(4.dp)
private const val NOD_TILT = -34f
private const val TARGET_COLUMNS = 3

/** What the deck view shows. */
data class SortState(
  val queue: List<CreatorEntity>,
  val topVideos: List<VideoEntity>,
  val folders: List<FolderSummary>,
  val filed: Int,
  val total: Int,
  val flight: Flight,
  val nodding: Long?,
  val canUndo: Boolean,
)

/** What the deck view can ask for; [onTarget] reports where each folder target sits. */
data class SortActions(
  val onFile: (Long) -> Unit,
  val onNewFolder: () -> Unit,
  val onUndo: () -> Unit,
  val onSkip: () -> Unit,
  val onFinishLater: () -> Unit,
  val onTarget: (Long, Offset) -> Unit,
  val onCard: (Offset) -> Unit,
)

/** One creator at a time: tap a folder and the card flies into it. */
@Composable
fun SortScreen(state: SortState, actions: SortActions, modifier: Modifier = Modifier) {
  val top = state.queue.first()
  OnboardingPage(modifier = modifier) {
    Spacer(Modifier.height(6.dp))
    PageTitle("Where does ${top.name} go?", size = 26.sp)
    SortProgress(state.filed, state.total)
    SortDeck(
      state.queue,
      state.topVideos,
      state.flight,
      Modifier.padding(top = 38.dp).height(238.dp).onGloballyPositioned { actions.onCard(it.boundsInRoot().center) },
    )
    SortTargets(state.folders, state.nodding, actions)
    FlowRow(
      Modifier.fillMaxWidth().padding(top = 14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Key("Undo", onClick = actions.onUndo, style = KeyStyle.Ghost, size = KeySize.Small, enabled = state.canUndo)
      Key("Skip this one", onClick = actions.onSkip, style = KeyStyle.Ghost, size = KeySize.Small)
      Key("Finish later", onClick = actions.onFinishLater, style = KeyStyle.Ghost, size = KeySize.Small)
    }
  }
}

@Composable
private fun SortProgress(filed: Int, total: Int) {
  val colors = plainTubeColors
  val fraction = if (total == 0) 0f else filed / total.toFloat()
  val width by animateFloatAsState(fraction, progressFill(), label = "sortProgress")
  Box(
    Modifier.padding(top = 12.dp).fillMaxWidth().height(8.dp).background(colors.surface3, BarShape).semantics {
      contentDescription = "$filed of $total filed"
      progressBarRangeInfo = ProgressBarRangeInfo(filed.toFloat(), 0f..total.toFloat())
    },
  ) {
    Box(Modifier.fillMaxWidth(width).height(8.dp).background(colors.primary, BarShape))
  }
}

@Composable
private fun SortTargets(folders: List<FolderSummary>, nodding: Long?, actions: SortActions) {
  val colors = plainTubeColors
  val cells: List<FolderSummary?> = folders + listOf(null)
  Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    cells.chunked(TARGET_COLUMNS).forEach { row ->
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        row.forEach { summary ->
          if (summary == null) {
            FolderCard(
              "New folder",
              colors.surface3,
              detail = "Add one",
              text = TargetFolderText,
              blank = true,
              modifier = Modifier.weight(1f).clickable(role = Role.Button, onClick = actions.onNewFolder),
            )
          } else {
            Target(summary, nodding == summary.folder.id, actions, Modifier.weight(1f))
          }
        }
        repeat(TARGET_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
      }
    }
  }
}

@Composable
private fun Target(summary: FolderSummary, nodding: Boolean, actions: SortActions, modifier: Modifier) {
  val colors = plainTubeColors
  val id = summary.folder.id
  val flap by animateFloatAsState(if (nodding) NOD_TILT else FLAP_REST, flapNod(), label = "nod")
  val color = FolderColor.entries.firstOrNull { it.name == summary.folder.color } ?: FolderColor.Sunflower
  FolderCard(
    summary.folder.name,
    colors.folders.getValue(color),
    detail = "${summary.creatorCount}",
    flap = flap,
    text = TargetFolderText,
    modifier =
      modifier
        .onGloballyPositioned { actions.onTarget(id, it.boundsInRoot().center) }
        .clickable(role = Role.Button, onClickLabel = "File here") { actions.onFile(id) },
  )
}

/** The end of the deck: everyone filed, or the rest left for later. */
@Composable
fun SortDone(unsorted: Int, onOpenLibrary: () -> Unit, modifier: Modifier = Modifier) {
  OnboardingPage(
    modifier = modifier,
    footer = { Key("Open my library", onClick = onOpenLibrary, style = KeyStyle.Primary, size = KeySize.Wide) },
  ) {
    Box(Modifier.fillMaxWidth().heightIn(min = 250.dp), contentAlignment = Alignment.Center) {
      FolderCard("Filed", plainTubeColors.folders.getValue(FolderColor.Sunflower), modifier = Modifier.width(150.dp))
    }
    PageTitle(if (unsorted > 0) "That is enough for now" else "Everyone has a folder")
    PageSub(
      if (unsorted > 0) {
        "${plural(unsorted, "creator")} stayed unsorted. Find them in Library when you want to file them."
      } else {
        "New uploads land in the right folder from now on."
      },
    )
  }
}
