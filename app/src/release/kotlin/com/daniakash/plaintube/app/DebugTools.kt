package com.daniakash.plaintube.app

import androidx.compose.runtime.Composable

/** Release builds have no debug screens. */
val DebugLinks: List<Pair<String, Route>> = emptyList()

// Same signatures as the debug build's versions, which do use the route.
@Suppress("UnusedParameter", "FunctionOnlyReturningConstant") fun isDebugRoute(route: Route): Boolean = false

@Suppress("UnusedParameter") @Composable fun DebugRoute(route: Route) = Unit

/** Release builds keep WebView debugging off. */
fun enableDebugTools() = Unit

@Suppress("UnusedParameter") fun tracePlayerFrame(widthDp: Float, heightDp: Float) = Unit
