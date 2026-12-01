package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.takeout.ImportDraft

/** What screens need from outside Compose: the library, the settings store and an import in progress. */
data class AppGraph(
  val library: PlainTubeDatabase,
  val settings: DataStore<Preferences>,
  val importDraft: MutableState<ImportDraft?> = mutableStateOf(null),
)

val LocalAppGraph = staticCompositionLocalOf<AppGraph?> { null }

/** The graph the activity (or a test) provides. */
val appGraph: AppGraph
  @Composable @ReadOnlyComposable get() = checkNotNull(LocalAppGraph.current) { "No AppGraph provided" }
