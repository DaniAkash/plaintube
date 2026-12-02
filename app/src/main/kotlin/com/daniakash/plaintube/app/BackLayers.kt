package com.daniakash.plaintube.app

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/**
 * One back handler per layer above the pages. Pops belong to NavDisplay so they keep the predictive back animation;
 * these are composed after it, so they win while enabled.
 */
@Composable
fun BackLayers(
  sheetOpen: Boolean,
  playerExpanded: Boolean,
  stack: List<Route>,
  onCloseSheet: () -> Unit,
  onDockPlayer: () -> Unit,
  onGoHome: () -> Unit,
) {
  val action = backAction(sheetOpen, playerExpanded, stack)
  BackHandler(enabled = action == BackAction.GoHome, onBack = onGoHome)
  BackHandler(enabled = action == BackAction.DockPlayer, onBack = onDockPlayer)
  BackHandler(enabled = action == BackAction.CloseSheet, onBack = onCloseSheet)
}
