package com.daniakash.plaintube.app

import android.content.Context
import androidx.compose.runtime.Composable
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.feeds.ChannelVideoSource
import com.daniakash.plaintube.modules.updates.UpdateSource

/** Release builds have no debug screens. */
val DebugLinks: List<Pair<String, Route>> = emptyList()

// Same signatures as the debug build's versions, which do use the route.
@Suppress("UnusedParameter", "FunctionOnlyReturningConstant") fun isDebugRoute(route: Route): Boolean = false

@Suppress("UnusedParameter") @Composable fun DebugRoute(route: Route) = Unit

/** Release builds keep WebView debugging off. */
fun enableDebugTools() = Unit

@Suppress("UnusedParameter") fun tracePlayerFrame(widthDp: Float, heightDp: Float) = Unit

/** Release builds always ask YouTube. */
@Suppress("UnusedParameter") fun debugFeedSource(real: ChannelVideoSource, context: Context): ChannelVideoSource = real

/** Release builds always ask GitHub. */
@Suppress("UnusedParameter") fun debugUpdateSource(real: UpdateSource, context: Context): UpdateSource = real

@Suppress("UnusedParameter") fun traceFeeds(message: String) = Unit

@Suppress("UnusedParameter") fun traceInvalidations(library: PlainTubeDatabase) = Unit
