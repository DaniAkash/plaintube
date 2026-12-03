package com.daniakash.plaintube.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Every screen PlainTube can show. Watch and the docked player are overlays, not routes. */
@Serializable sealed interface Route : NavKey

@Serializable data object Welcome : Route

@Serializable data object Consent : Route

@Serializable data object ImportGuide : Route

@Serializable data object ImportPick : Route

@Serializable data object ImportUnpack : Route

@Serializable data object ImportPreview : Route

@Serializable data object NameFolders : Route

@Serializable data object SortCreators : Route

/** [Consent] on the way to restoring a backup instead of importing from Takeout. */
@Serializable data object RestoreConsent : Route

@Serializable data object RestorePick : Route

@Serializable data object RestorePreview : Route

@Serializable data object Home : Route

@Serializable data object Folders : Route

@Serializable data class FolderDetail(val id: Long) : Route

@Serializable data object Playlists : Route

@Serializable data class PlaylistDetail(val id: String) : Route

@Serializable data class PlaylistEdit(val id: String) : Route

@Serializable data object Library : Route

@Serializable data class Creator(val id: String) : Route

@Serializable data object History : Route

@Serializable data object Search : Route

@Serializable data object Settings : Route

/** A debug-build screen for trying YouTube's player on its own. */
@Serializable data object PlayerLab : Route

/** The four bottom tabs, in tab bar order. */
val TabRoots: List<Route> = listOf(Home, Folders, Playlists, Library)

private val Onboarding: Set<Route> =
  setOf(
    Welcome,
    Consent,
    ImportGuide,
    ImportPick,
    ImportUnpack,
    ImportPreview,
    NameFolders,
    SortCreators,
    RestoreConsent,
    RestorePick,
    RestorePreview,
  )

fun isTabRoot(route: Route): Boolean = route in TabRoots

/** Onboarding screens, and the same pages opened from settings, hide the top bar and tabs. */
fun isImmersive(route: Route): Boolean = route in Onboarding

/** The tab to highlight: the top of the stack if it is a tab, else the tab the stack started from. */
fun activeTab(stack: List<Route>): Route? = stack.lastOrNull()?.takeIf(::isTabRoot) ?: stack.firstOrNull(::isTabRoot)

/** Page turns go forward to tabs on the right, backward to tabs on the left. */
fun tabDirection(current: Route?, target: Route): Int =
  if (TabRoots.indexOf(target) >= TabRoots.indexOf(current)) 1 else -1

private val FixedTitles: Map<Route, String> =
  mapOf(
    Welcome to "Welcome",
    Consent to "Before you start",
    ImportGuide to "Export from Takeout",
    ImportPick to "Choose your file",
    ImportUnpack to "Reading your export",
    ImportPreview to "Import preview",
    NameFolders to "Name your folders",
    SortCreators to "Sort channels",
    RestoreConsent to "Before you start",
    RestorePick to "Choose your backup",
    RestorePreview to "Review your backup",
    Home to "Home",
    Folders to "Folders",
    Playlists to "Playlists",
    Library to "Library",
    History to "History",
    Search to "Search",
    Settings to "About and settings",
    PlayerLab to "Player lab",
  )

fun routeTitle(route: Route): String =
  FixedTitles[route]
    ?: when (route) {
      is FolderDetail -> "Folder"
      is PlaylistDetail -> "Playlist"
      is PlaylistEdit -> "Edit playlist"
      is Creator -> "Channel"
      else -> ""
    }
