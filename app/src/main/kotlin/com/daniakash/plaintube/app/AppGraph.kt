package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.daniakash.plaintube.modules.db.PlainTubeDatabase

/** What screens need from outside Compose: the library and the settings store. */
data class AppGraph(val library: PlainTubeDatabase, val settings: DataStore<Preferences>)

val LocalAppGraph = staticCompositionLocalOf<AppGraph?> { null }

/** The graph the activity (or a test) provides. */
val appGraph: AppGraph
  @Composable @ReadOnlyComposable get() = checkNotNull(LocalAppGraph.current) { "No AppGraph provided" }
