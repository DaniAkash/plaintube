package com.daniakash.plaintube.app

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf

/** What a screen puts in the top bar: its own title (a folder's name, say) and trailing actions. */
data class TopBarContent(val title: String?, val actions: (@Composable RowScope.() -> Unit)? = null)

/** Lets a screen fill the top bar while it is on top of the stack. */
data class TopBarSlots(val set: (Route, TopBarContent?) -> Unit)

val LocalTopBarSlots = staticCompositionLocalOf { TopBarSlots(set = { _, _ -> }) }

/** Shows [title] and the [content] actions in the shell's top bar while [route] is composed. */
@Composable
fun ScreenTopBar(route: Route, title: String?, content: (@Composable RowScope.() -> Unit)? = null) {
  val slots = LocalTopBarSlots.current
  // The top bar lives in the shell, outside this screen, so the screen registers and clears its content there.
  DisposableEffect(route, title) {
    slots.set(route, TopBarContent(title, content))
    onDispose { slots.set(route, null) }
  }
}
