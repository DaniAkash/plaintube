package com.daniakash.plaintube.app

/** What the back gesture does, innermost layer first. */
enum class BackAction {
  CloseSheet,
  DockPlayer,
  Pop,
  GoHome,
  Exit,
}

fun backAction(sheetOpen: Boolean, playerExpanded: Boolean, stack: List<Route>): BackAction =
  when {
    sheetOpen -> BackAction.CloseSheet
    playerExpanded -> BackAction.DockPlayer
    stack.size > 1 -> BackAction.Pop
    stack.lastOrNull()?.let { isTabRoot(it) && it != Home } == true -> BackAction.GoHome
    else -> BackAction.Exit
  }
