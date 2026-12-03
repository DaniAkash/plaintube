package com.daniakash.plaintube.app

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.daniakash.plaintube.components.feedback.LocalSnackbars
import com.daniakash.plaintube.components.feedback.Snack
import com.daniakash.plaintube.components.feedback.SnackbarLayer
import com.daniakash.plaintube.components.feedback.snackbarsInto
import com.daniakash.plaintube.components.player.EmbedPlayer
import com.daniakash.plaintube.components.player.LocalEmbedPlayer
import com.daniakash.plaintube.components.player.PlayerController
import com.daniakash.plaintube.components.player.PlayerSlots
import com.daniakash.plaintube.components.player.rememberIsInPipMode
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.components.sheets.SheetContent
import com.daniakash.plaintube.components.sheets.SheetLayer
import com.daniakash.plaintube.components.sheets.Sheets
import com.daniakash.plaintube.ui.theme.plainTubeColors
import kotlin.math.roundToInt

private val SNACK_ABOVE_TABS = 88.dp
private val SNACK_ABOVE_FOOTER = 92.dp
private val SNACK_GAP = 8.dp
private val SNACK_WATCHING = 16.dp

/** The keyboard's height less the navigation bar, which the tab bar and sheets already pad for. */
private val KeyboardAboveNavigation
  @Composable get() = WindowInsets.ime.exclude(WindowInsets.navigationBars)

private fun topBarSlotsIn(topBars: MutableMap<Route, TopBarContent>) =
  TopBarSlots(set = { route, content -> if (content == null) topBars.remove(route) else topBars[route] = content })

/** Keeps the snackbar clear of the tab bar, or of the onboarding footer when there are no tabs. */
private fun Modifier.aboveTabs(immersive: Boolean): Modifier =
  navigationBarsPadding().padding(bottom = if (immersive) SNACK_ABOVE_FOOTER else SNACK_ABOVE_TABS)

/** Places this element, centred, just above the top of [slot]: the snackbar sits over the dock, never on the player. */
private fun Modifier.aboveSlot(slot: State<Rect?>, gap: Dp): Modifier = layout { measurable, constraints ->
  val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
  layout(constraints.maxWidth, constraints.maxHeight) {
    val top = slot.value?.top ?: constraints.maxHeight.toFloat()
    placeable.place((constraints.maxWidth - placeable.width) / 2, (top - gap.toPx()).roundToInt() - placeable.height)
  }
}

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
  var snack by remember { mutableStateOf<Snack?>(null) }
  val topBars = remember { mutableStateMapOf<Route, TopBarContent>() }
  val topBarSlots = remember { topBarSlotsIn(topBars) }
  val snackbars = remember { snackbarsInto { snack = it } }
  val navigator = remember(stack) { navigatorFor(stack, direction) }
  val player = LocalEmbedPlayer.current
  val sheets = remember(player) { sheetsOver(player) { sheet = it } }
  val shellPlayer = rememberShellPlayer(player, sheets, navigator, snackbars)
  val controller = shellPlayer.controller
  val slots = remember { PlayerSlots() }
  val routes = stack.filterIsInstance<Route>()
  // Back from a picture-in-picture window, the video is in front again.
  val inPip = rememberIsInPipMode(onLeave = { controller?.expand?.invoke() })

  ProvidePlayer(shellPlayer) {
    CompositionLocalProvider(
      LocalNavigator provides navigator,
      LocalSheets provides sheets,
      LocalSnackbars provides snackbars,
      LocalTopBarSlots provides topBarSlots,
    ) {
      // The keyboard resizes the shell instead of panning the window, so the top bar stays on screen.
      Box(modifier.fillMaxSize().background(plainTubeColors.bg).windowInsetsPadding(KeyboardAboveNavigation)) {
        val watching = controller?.watching == true
        val docked = controller?.docked == true
        // The open watch view covers the pages, so screen readers and tests should not find them under it.
        ShellColumn(
          stack,
          direction,
          routes,
          dark,
          onToggleTheme,
          navigator,
          topBars,
          if (watching) Modifier.clearAndSetSemantics {} else Modifier,
          dock = {
            if (docked) ShellDock(shellPlayer, slots)
            else if (controller?.kept == true) ShellQueueBar(shellPlayer, slots)
          },
          content,
        )
        if (controller != null) ShellPlayerLayers(shellPlayer, slots, player, navigator, snackbars, inPip)
        // Nothing of PlainTube's may cover the player, and in a picture-in-picture window the player is all there is.
        if (!inPip) {
          ShellSnackbar(snack, controller, slots, immersive = isImmersive(routes.lastOrNull() ?: start)) {
            snack = null
          }
          SheetLayer(sheet, onDismiss = sheets.close)
        }
        BackLayers(
          sheetOpen = sheet != null,
          playerExpanded = watching,
          stack = routes,
          onCloseSheet = sheets.close,
          onDockPlayer = { controller?.dock?.invoke() },
          onGoHome = { navigator.openTab(Home) },
        )
      }
    }
  }
}

/** The snackbar, clear of the tabs, of the docked player and of the queue bar. */
@Composable
private fun BoxScope.ShellSnackbar(
  snack: Snack?,
  controller: PlayerController?,
  slots: PlayerSlots,
  immersive: Boolean,
  onDismiss: () -> Unit,
) {
  val place =
    when {
      controller?.docked == true -> Modifier.aboveSlot(slots.dock, SNACK_GAP)
      controller?.watching == true ->
        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = SNACK_WATCHING)
      controller?.kept == true && !immersive -> Modifier.aboveSlot(slots.bar, SNACK_GAP)
      else -> Modifier.align(Alignment.BottomCenter).aboveTabs(immersive)
    }
  SnackbarLayer(snack, onDismiss, place)
}

/** Sheets that hide and pause the player while they cover it, and bring it back when they close. */
private fun sheetsOver(player: Lazy<EmbedPlayer>?, show: (SheetContent?) -> Unit): Sheets {
  fun coverPlayer(open: Boolean) {
    if (player?.isInitialized() == true) player.value.onCovered(open)
  }
  return Sheets(
    open = {
      show(it)
      coverPlayer(open = true)
    },
    close = {
      show(null)
      coverPlayer(open = false)
    },
  )
}

@Composable
private fun ShellColumn(
  stack: NavBackStack<NavKey>,
  direction: MutableIntState,
  routes: List<Route>,
  dark: Boolean,
  onToggleTheme: () -> Unit,
  navigator: Navigator,
  topBars: Map<Route, TopBarContent>,
  modifier: Modifier,
  dock: @Composable () -> Unit,
  content: @Composable (Route) -> Unit,
) {
  val top = routes.lastOrNull() ?: Home
  val immersive = isImmersive(top)
  Column(modifier.fillMaxSize()) {
    if (!immersive) {
      TopBar(
        route = top,
        dark = dark,
        onBack = navigator.back,
        onSearch = { navigator.go(Search) },
        onToggleTheme = onToggleTheme,
        onSettings = { navigator.go(Settings) },
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        content = topBars[top],
        updateAvailable = isUpdateAvailable(),
      )
    }
    Pages(stack, direction, Modifier.weight(1f), content)
    if (!immersive) dock()
    if (!immersive) {
      TabBar(activeTab(routes), navigator.openTab, Modifier.windowInsetsPadding(WindowInsets.navigationBars))
    }
  }
}

/** Whether the gear points out a newer PlainTube; shell-only tests have no graph to ask. */
@Composable
private fun isUpdateAvailable(): Boolean {
  val updates = LocalAppGraph.current?.updates ?: return false
  return updates.status.collectAsStateWithLifecycle().value?.offer?.announced == true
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
        Box(Modifier.fillMaxSize().pageTurn(direction.intValue).background(plainTubeColors.bg)) {
          content(route as Route)
        }
      }
    },
  )
}
