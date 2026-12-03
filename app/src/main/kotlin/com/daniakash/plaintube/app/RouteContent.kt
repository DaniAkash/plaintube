package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import com.daniakash.plaintube.screens.history.HistoryRoute
import com.daniakash.plaintube.screens.home.HomeRoute
import com.daniakash.plaintube.screens.importing.ImportGuideRoute
import com.daniakash.plaintube.screens.importing.ImportPickRoute
import com.daniakash.plaintube.screens.importing.ImportPreviewRoute
import com.daniakash.plaintube.screens.importing.ImportUnpackRoute
import com.daniakash.plaintube.screens.library.LibraryRoute
import com.daniakash.plaintube.screens.namefolders.NameFoldersRoute
import com.daniakash.plaintube.screens.playlist.PlaylistRoute
import com.daniakash.plaintube.screens.playlistedit.PlaylistEditRoute
import com.daniakash.plaintube.screens.playlists.PlaylistsRoute
import com.daniakash.plaintube.screens.restore.RestorePickRoute
import com.daniakash.plaintube.screens.restore.RestorePreviewRoute
import com.daniakash.plaintube.screens.search.SearchRoute
import com.daniakash.plaintube.screens.settings.SettingsRoute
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
    Consent -> ConsentRoute(nav, next = ImportGuide)
    ImportGuide -> ImportGuideRoute(nav)
    ImportPick -> ImportPickRoute(nav)
    ImportUnpack -> ImportUnpackRoute(nav)
    ImportPreview -> ImportPreviewRoute(nav)
    NameFolders -> NameFoldersRoute(nav)
    SortCreators -> SortCreatorsRoute(nav)
    RestoreConsent -> ConsentRoute(nav, next = RestorePick)
    RestorePick -> RestorePickRoute(nav)
    RestorePreview -> RestorePreviewRoute(nav)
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
    Library -> LibraryRoute(nav)
    History -> HistoryRoute(History)
    Search -> SearchRoute(nav)
    Settings -> SettingsRoute(nav)
    else -> PlaceholderRoute(route, nav, onFinishOnboarding = rememberFinishOnboarding(nav))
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
  fun start(next: Route, consent: Route) {
    scope.launch {
      val agreed = store.appSettings().first().consentVersion >= CONSENT_VERSION
      nav.go(if (agreed) next else consent)
    }
  }
  WelcomeScreen(
    onImport = { start(next = ImportGuide, consent = Consent) },
    onRestore = { start(next = RestorePick, consent = RestoreConsent) },
  )
}

@Composable
private fun ConsentRoute(nav: Navigator, next: Route) {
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
        if (before.onboarded) nav.setRoot(Home) else nav.replace(next)
      }
    },
  )
}
