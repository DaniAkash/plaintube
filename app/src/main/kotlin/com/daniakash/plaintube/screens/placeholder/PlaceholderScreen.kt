package com.daniakash.plaintube.screens.placeholder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** Stands in for a screen until it is built: its title and the ways onward. */
@Composable
fun PlaceholderScreen(
  title: String,
  immersive: Boolean,
  links: List<Pair<String, () -> Unit>>,
  modifier: Modifier = Modifier,
) {
  val colors = plainTubeColors
  val inset = if (immersive) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier
  Column(
    modifier.fillMaxSize().then(inset).padding(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (immersive) {
      Text(
        title,
        style = MaterialTheme.typography.displaySmall,
        color = colors.text,
        modifier = Modifier.semantics { heading() },
      )
    }
    Text(
      "This screen arrives in a later part of the build.",
      style = MaterialTheme.typography.bodyLarge,
      color = colors.muted,
    )
    if (immersive) Spacer(Modifier.weight(1f))
    links.forEachIndexed { i, (label, onClick) ->
      Key(
        label,
        onClick = onClick,
        style = if (immersive && i == 0) KeyStyle.Primary else KeyStyle.Default,
        size = if (immersive) KeySize.Wide else KeySize.Regular,
      )
    }
  }
}
