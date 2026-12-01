package com.daniakash.plaintube.app

import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey

/** What screens can ask of navigation. A bundle of functions, so screens never touch the back stack. */
data class Navigator(
  val go: (Route) -> Unit,
  val back: () -> Unit,
  val setRoot: (Route) -> Unit,
  val openTab: (Route) -> Unit,
)

val LocalNavigator = staticCompositionLocalOf { Navigator(go = {}, back = {}, setRoot = {}, openTab = {}) }

/** Pushes [route], turning the page forward. */
fun MutableList<NavKey>.push(route: Route, direction: MutableIntState) {
  direction.intValue = 1
  add(route)
}

/** Pops one screen, turning the page back. Returns false at the root. */
fun MutableList<NavKey>.pop(direction: MutableIntState): Boolean {
  if (size <= 1) return false
  direction.intValue = -1
  removeAt(lastIndex)
  return true
}

/** Replaces the whole stack with [route], as tabs and the end of onboarding do. */
fun MutableList<NavKey>.replaceRoot(route: Route, dir: Int, direction: MutableIntState) {
  direction.intValue = dir
  add(route)
  subList(0, lastIndex).clear()
}

fun navigatorFor(stack: MutableList<NavKey>, direction: MutableIntState): Navigator =
  Navigator(
    go = { stack.push(it, direction) },
    back = { stack.pop(direction) },
    setRoot = { stack.replaceRoot(it, dir = 1, direction) },
    openTab = { tab ->
      val top = stack.lastOrNull() as? Route
      if (top != tab || stack.size > 1) stack.replaceRoot(tab, tabDirection(top, tab), direction)
    },
  )
