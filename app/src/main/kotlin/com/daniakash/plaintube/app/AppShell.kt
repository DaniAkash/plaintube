package com.daniakash.plaintube.app

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.daniakash.plaintube.components.player.LocalEmbedPlayer
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.components.sheets.SheetContent
import com.daniakash.plaintube.components.sheets.SheetLayer
import com.daniakash.plaintube.components.sheets.Sheets
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** The frame around every screen: top bar, pages with 3D page turns, tab bar, and the layers above them. */
@Composable
fun AppShell(
  start: Route,
  dark: Boolean,
  onToggleTheme: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable (Route) -> Unit,
) {
  val stack = rememberNavBackStack(start)
  val direction = remember { mutableIntStateOf(1) }
  var sheet by remember { mutableStateOf<SheetContent?>(null) }
  val navigator = remember(stack) { navigatorFor(stack, direction) }
  val player = LocalEmbedPlayer.current
  val sheets =
    remember(player) {
      fun coverPlayer(open: Boolean) {
        if (player?.isInitialized() == true) player.value.onSheet(open)
      }
      Sheets(
        open = {
          sheet = it
          coverPlayer(open = true)
        },
        close = {
          sheet = null
          coverPlayer(open = false)
        },
      )
    }
  val routes = stack.filterIsInstance<Route>()
  val top = routes.lastOrNull() ?: start
  val immersive = isImmersive(top)

  CompositionLocalProvider(LocalNavigator provides navigator, LocalSheets provides sheets) {
    Box(modifier.fillMaxSize().background(plainTubeColors.bg)) {
      Column(Modifier.fillMaxSize()) {
        if (!immersive) {
          TopBar(
            route = top,
            dark = dark,
            onBack = navigator.back,
            onSearch = { navigator.go(Search) },
            onToggleTheme = onToggleTheme,
            onSettings = { navigator.go(Settings) },
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
          )
        }
        Pages(stack, direction, Modifier.weight(1f), content)
        if (!immersive) {
          TabBar(activeTab(routes), navigator.openTab, Modifier.windowInsetsPadding(WindowInsets.navigationBars))
        }
      }
      SheetLayer(sheet, onDismiss = sheets.close)
      BackLayers(
        sheetOpen = sheet != null,
        playerExpanded = false,
        stack = routes,
        onCloseSheet = sheets.close,
        onDockPlayer = {},
        onGoHome = { navigator.openTab(Home) },
      )
    }
  }
}

private fun pageTurnTransform() =
  ContentTransform(
    targetContentEnter = EnterTransition.None,
    initialContentExit = ExitTransition.None,
    sizeTransform = null,
  )

@Composable
private fun Pages(
  stack: NavBackStack<NavKey>,
  direction: MutableIntState,
  modifier: Modifier,
  content: @Composable (Route) -> Unit,
) {
  val bg = plainTubeColors.bg
  NavDisplay(
    backStack = stack,
    modifier = modifier,
    onBack = { stack.pop(direction) },
    transitionSpec = { pageTurnTransform() },
    popTransitionSpec = {
      direction.intValue = -1
      pageTurnTransform()
    },
    predictivePopTransitionSpec = {
      direction.intValue = -1
      pageTurnTransform()
    },
    entryProvider = { key ->
      NavEntry(key) { route ->
        Box(Modifier.fillMaxSize().pageTurn(direction.intValue).background(bg)) { content(route as Route) }
      }
    },
  )
}
