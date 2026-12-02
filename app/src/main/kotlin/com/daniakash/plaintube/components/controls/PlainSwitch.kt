package com.daniakash.plaintube.components.controls

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.motion.switchThumb
import com.daniakash.plaintube.ui.motion.switchTrack
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val ThumbInset = 3.dp
private val TrackShape = RoundedCornerShape(14.dp)
private val ThumbShadow = Color(0x40281808)

/** The prototype's switch: a 46 x 28 track and a white thumb. Draws only; the row owns the toggle. */
@Composable
fun PlainSwitchTrack(checked: Boolean, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  val x = animateDpAsState(if (checked) 18.dp else 0.dp, switchThumb(), label = "thumb")
  val track by animateColorAsState(if (checked) colors.primary else colors.surface3, switchTrack(), label = "track")
  Box(modifier.size(width = 46.dp, height = 28.dp).background(track, TrackShape)) {
    Box(
      Modifier.offset { IntOffset((ThumbInset + x.value).roundToPx(), ThumbInset.roundToPx()) }
        .size(22.dp)
        .dropShadow(CircleShape, Shadow(radius = 5.dp, color = ThumbShadow, offset = DpOffset(0.dp, 2.dp)))
        .background(Color.White, CircleShape),
    )
  }
}

/** A switch that toggles from anywhere on itself. */
@Composable
fun PlainSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
  PlainSwitchTrack(checked, modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange))
}

/** A settings row: title, optional detail, and a switch; the whole row toggles. */
@Composable
fun SwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  detail: String? = null,
) {
  val colors = plainTubeColors
  Row(
    modifier
      .fillMaxWidth()
      .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
      .defaultMinSize(minHeight = 52.dp)
      .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        title,
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = MaterialTheme.typography.labelLarge.fontWeight),
      )
      if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.muted)
    }
    PlainSwitchTrack(checked)
  }
}
