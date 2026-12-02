package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable
import com.daniakash.plaintube.screens.placeholder.PlaceholderScreen

private val OnboardingNext: Map<Route, Pair<String, Route>> =
  mapOf(
    Welcome to ("Get started" to Consent),
    Consent to ("Agree and continue" to ImportGuide),
    ImportGuide to ("I have my export" to ImportPick),
    ImportPick to ("Read my export" to ImportUnpack),
    ImportUnpack to ("Continue" to ImportPreview),
    ImportPreview to ("Import" to NameFolders),
    NameFolders to ("Continue" to SortCreators),
  )

private fun destinations(route: Route): List<Pair<String, Route>> =
  OnboardingNext[route]?.let(::listOf)
    ?: when (route) {
      Folders -> listOf("Open a folder" to FolderDetail(id = 0))
      Playlists -> listOf("Open Watch later" to PlaylistDetail(id = "WL"))
      is PlaylistDetail -> listOf("Edit this playlist" to PlaylistEdit(route.id))
      Library -> listOf("History" to History, "Search" to Search, "A creator" to Creator(id = "UC")) + DebugLinks
      else -> emptyList()
    }

/** Every route as a placeholder, wired so the whole navigation graph can be walked. */
@Composable
fun PlaceholderRoute(route: Route, nav: Navigator, onFinishOnboarding: () -> Unit) {
  if (isDebugRoute(route)) {
    DebugRoute(route)
    return
  }
  val links: List<Pair<String, () -> Unit>> =
    if (route == SortCreators) {
      listOf("Finish" to onFinishOnboarding)
    } else {
      destinations(route).map { (label, target) -> label to { nav.go(target) } }
    }
  PlaceholderScreen(routeTitle(route), isImmersive(route), links)
}
