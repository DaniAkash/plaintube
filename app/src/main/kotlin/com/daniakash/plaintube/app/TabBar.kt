package com.daniakash.plaintube.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.PRESS_CHIP
import com.daniakash.plaintube.components.controls.pressScaleOf
import com.daniakash.plaintube.components.controls.scaledBy
import com.daniakash.plaintube.ui.icons.LucideFolder
import com.daniakash.plaintube.ui.icons.LucideHome
import com.daniakash.plaintube.ui.icons.LucideLibrary
import com.daniakash.plaintube.ui.icons.LucideListPlay
import com.daniakash.plaintube.ui.motion.PerspectiveTabs
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.motion.tabPill
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val TabShape = RoundedCornerShape(18.dp)
private const val PILL_TILT = 5f
private const val FADE_STOP = 0.18f

private fun tabIcon(route: Route): ImageVector =
  when (route) {
    Folders -> LucideFolder
    Playlists -> LucideListPlay
    Library -> LucideLibrary
    else -> LucideHome
  }

@Composable
fun TabBar(active: Route?, onSelect: (Route) -> Unit, modifier: Modifier = Modifier) {
  val bg = plainTubeColors.bg
  Row(
    modifier
      .fillMaxWidth()
      .background(Brush.verticalGradient(0f to Color.Transparent, FADE_STOP to bg))
      .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 14.dp)
      .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    TabRoots.forEach { tab ->
      TabButton(tab, selected = tab == active, onClick = { onSelect(tab) }, modifier = Modifier.weight(1f))
    }
  }
}

@Composable
private fun TabButton(tab: Route, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
  val colors = plainTubeColors
  val source = remember { MutableInteractionSource() }
  val lift by animateFloatAsState(if (selected) 1f else 0f, tabPill(), label = "tabLift")
  val ink by animateColorAsState(if (selected) colors.onSoft else colors.muted, label = "tabInk")
  val fill by animateColorAsState(if (selected) colors.primarySoft else Color.Transparent, label = "tabFill")
  Column(
    modifier
      .height(54.dp)
      .scaledBy(pressScaleOf(PRESS_CHIP, source))
      .graphicsLayer {
        translationY = -2.dp.toPx() * lift
        rotationX = PILL_TILT * lift
        cameraDistance = cameraDistanceFor(PerspectiveTabs)
      }
      .clip(TabShape)
      .background(fill)
      .selectable(
        selected = selected,
        interactionSource = source,
        indication = null,
        role = Role.Tab,
        onClick = onClick,
      ),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
  ) {
    Icon(tabIcon(tab), contentDescription = null, tint = ink, modifier = Modifier.size(21.dp))
    Text(routeTitle(tab), style = MaterialTheme.typography.labelSmall, color = ink)
  }
}
