package com.daniakash.plaintube.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daniakash.plaintube.components.controls.SwitchRow
import com.daniakash.plaintube.components.legal.LegalSheet
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.modules.legal.CONSENT_VERSION
import com.daniakash.plaintube.modules.settings.AppSettings
import com.daniakash.plaintube.modules.settings.appSettings
import com.daniakash.plaintube.modules.settings.updateSettings
import com.daniakash.plaintube.screens.consent.ConsentScreen
import com.daniakash.plaintube.screens.creator.CreatorRoute
import com.daniakash.plaintube.screens.folder.FolderRoute
import com.daniakash.plaintube.screens.folders.FoldersRoute
import com.daniakash.plaintube.screens.home.HomeRoute
import com.daniakash.plaintube.screens.importing.ImportGuideRoute
import com.daniakash.plaintube.screens.importing.ImportPickRoute
import com.daniakash.plaintube.screens.importing.ImportPreviewRoute
import com.daniakash.plaintube.screens.importing.ImportUnpackRoute
import com.daniakash.plaintube.screens.namefolders.NameFoldersRoute
import com.daniakash.plaintube.screens.placeholder.PlaceholderScreen
import com.daniakash.plaintube.screens.playlist.PlaylistRoute
import com.daniakash.plaintube.screens.playlistedit.PlaylistEditRoute
import com.daniakash.plaintube.screens.playlists.PlaylistsRoute
import com.daniakash.plaintube.screens.sort.SortCreatorsRoute
import com.daniakash.plaintube.screens.welcome.WelcomeScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Where the app opens: onboarding until it is done, consent again when the policy changed, else Home. */
fun startRoute(settings: AppSettings): Route =
  when {
    !settings.onboarded -> Welcome
    settings.consentVersion < CONSENT_VERSION -> Consent
    else -> Home
  }

/** Draws the screen for [route]. */
@Composable
fun RouteContent(route: Route) {
  val nav = LocalNavigator.current
  if (isImmersive(route)) OnboardingContent(route, nav) else LibraryContent(route, nav)
}

@Composable
private fun OnboardingContent(route: Route, nav: Navigator) {
  when (route) {
    Welcome -> WelcomeRoute(nav)
    Consent -> ConsentRoute(nav)
    ImportGuide -> ImportGuideRoute(nav)
    ImportPick -> ImportPickRoute(nav)
    ImportUnpack -> ImportUnpackRoute(nav)
    ImportPreview -> ImportPreviewRoute(nav)
    NameFolders -> NameFoldersRoute(nav)
    SortCreators -> SortCreatorsRoute(nav)
    else -> PlaceholderRoute(route, nav, onFinishOnboarding = rememberFinishOnboarding(nav))
  }
}

@Composable
private fun LibraryContent(route: Route, nav: Navigator) {
  when (route) {
    Home -> HomeRoute(nav)
    Folders -> FoldersRoute(nav)
    is FolderDetail -> FolderRoute(route, nav)
    is Creator -> CreatorRoute(route, nav)
    Playlists -> PlaylistsRoute(nav)
    is PlaylistDetail -> PlaylistRoute(route, nav)
    is PlaylistEdit -> PlaylistEditRoute(route)
    Library -> LibraryPlaceholder(nav)
    Settings -> PlaybackSettings()
    else -> PlaceholderRoute(route, nav, onFinishOnboarding = rememberFinishOnboarding(nav))
  }
}

/** Settings until the full screen lands: how videos open. */
@Composable
private fun PlaybackSettings() {
  val store = appGraph.settings
  val scope = rememberCoroutineScope()
  val settings by remember(store) { store.appSettings() }.collectAsStateWithLifecycle(null)
  val current = settings ?: return
  Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
    Text(
      "Playback",
      style = MaterialTheme.typography.titleSmall,
      modifier = Modifier.padding(top = 18.dp, bottom = 10.dp).semantics { heading() },
    )
    SwitchRow(
      "Open videos in the YouTube app",
      checked = current.openInYouTubeApp,
      onCheckedChange = { on -> scope.launch { store.updateSettings { it.copy(openInYouTubeApp = on) } } },
      detail = "Handy if you have Premium. Premium features work in YouTube's app.",
    )
  }
}

/** Marks onboarding done, opens Home and fetches the new library's uploads. */
@Composable
fun rememberFinishOnboarding(nav: Navigator): () -> Unit {
  val graph = appGraph
  val scope = rememberCoroutineScope()
  return {
    scope.launch {
      graph.settings.updateSettings { it.copy(onboarded = true) }
      nav.setRoot(Home)
      graph.feeds.refreshIfStale()
    }
  }
}

@Composable
private fun WelcomeRoute(nav: Navigator) {
  val store = appGraph.settings
  val scope = rememberCoroutineScope()
  WelcomeScreen(
    onImport = {
      scope.launch {
        val agreed = store.appSettings().first().consentVersion >= CONSENT_VERSION
        nav.go(if (agreed) ImportGuide else Consent)
      }
    },
  )
}

@Composable
private fun ConsentRoute(nav: Navigator) {
  val store = appGraph.settings
  val sheets = LocalSheets.current
  val scope = rememberCoroutineScope()
  ConsentScreen(
    onBack = if (nav.canGoBack()) nav.back else null,
    onOpenLegal = { doc -> sheets.open { LegalSheet(doc, onClose = sheets.close) } },
    onAgree = {
      scope.launch {
        val before = store.appSettings().first()
        store.updateSettings { it.copy(consentVersion = CONSENT_VERSION) }
        if (before.onboarded) nav.setRoot(Home) else nav.replace(ImportGuide)
      }
    },
  )
}

/** Library until its screen lands: History, Search and the first followed creator. */
@Composable
private fun LibraryPlaceholder(nav: Navigator) {
  val db = appGraph.library
  val first by remember(db) { db.creators().observeFollowed() }.collectAsStateWithLifecycle(emptyList())
  val links =
    listOfNotNull(
      "History" to { nav.go(History) },
      "Search" to { nav.go(Search) },
      first.firstOrNull()?.let { c -> c.name to { nav.go(Creator(c.id)) } },
    ) + DebugLinks.map { (label, target) -> label to { nav.go(target) } }
  PlaceholderScreen(routeTitle(Library), immersive = false, links = links)
}
