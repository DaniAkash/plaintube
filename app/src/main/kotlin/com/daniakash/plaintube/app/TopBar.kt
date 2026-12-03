package com.daniakash.plaintube.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.PlainIconButton
import com.daniakash.plaintube.ui.icons.BrandMark
import com.daniakash.plaintube.ui.icons.LucideChevronLeft
import com.daniakash.plaintube.ui.icons.LucideMoon
import com.daniakash.plaintube.ui.icons.LucideSearch
import com.daniakash.plaintube.ui.icons.LucideSettings
import com.daniakash.plaintube.ui.icons.LucideSun
import com.daniakash.plaintube.ui.theme.WordmarkStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

/**
 * Brand and shortcuts on a tab root; back and the screen title everywhere else. [updateAvailable] puts a dot on the
 * gear.
 */
@Composable
fun TopBar(
  route: Route,
  dark: Boolean,
  onBack: () -> Unit,
  onSearch: () -> Unit,
  onToggleTheme: () -> Unit,
  onSettings: () -> Unit,
  modifier: Modifier = Modifier,
  content: TopBarContent? = null,
  updateAvailable: Boolean = false,
) {
  Row(
    modifier.fillMaxWidth().height(52.dp).padding(start = 14.dp, end = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (isTabRoot(route)) {
      Row(
        Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BrandMark()
        Text("PlainTube", style = WordmarkStyle, color = plainTubeColors.text)
      }
      PlainIconButton(LucideSearch, "Search your library", onSearch, bare = true)
      PlainIconButton(
        if (dark) LucideSun else LucideMoon,
        if (dark) "Use light theme" else "Use dark theme",
        onToggleTheme,
        bare = true,
      )
      SettingsButton(onSettings, updateAvailable)
    } else {
      PlainIconButton(LucideChevronLeft, "Back", onBack, bare = true)
      Text(
        content?.title ?: routeTitle(route),
        modifier = Modifier.weight(1f).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        color = plainTubeColors.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      content?.actions?.invoke(this)
    }
  }
}

@Composable
private fun SettingsButton(onClick: () -> Unit, updateAvailable: Boolean) {
  Box {
    PlainIconButton(
      LucideSettings,
      if (updateAvailable) "About and settings, update available" else "About and settings",
      onClick,
      bare = true,
    )
    if (updateAvailable) {
      Box(
        Modifier.align(Alignment.TopEnd)
          .padding(top = 8.dp, end = 5.dp)
          .size(8.dp)
          .background(plainTubeColors.primary, CircleShape),
      )
    }
  }
}
