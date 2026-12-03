package com.daniakash.plaintube.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.controls.PlainSwitchTrack
import com.daniakash.plaintube.ui.icons.LucideChevronRight
import com.daniakash.plaintube.ui.icons.LucidePictureInPicture
import com.daniakash.plaintube.ui.theme.PillShape
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val NoteShape = RoundedCornerShape(13.dp)

/** A section heading in About and settings. */
@Composable
fun SettingsSection(title: String, modifier: Modifier = Modifier) {
  Text(
    title,
    style = MaterialTheme.typography.titleSmall,
    modifier = modifier.padding(top = 22.dp, bottom = 10.dp).semantics { heading() },
  )
}

/** A small capitalised label over a control. */
@Composable
fun ControlLabel(text: String) {
  Text(
    text.uppercase(),
    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.88.sp),
    color = plainTubeColors.faint,
    modifier = Modifier.padding(top = 12.dp, bottom = 9.dp),
  )
}

/** A pill of mutually exclusive choices; the chosen one lifts onto a card. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.background(colors.surface2, PillShape)
      .border(1.dp, colors.line, PillShape)
      .padding(3.dp)
      .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    options.forEach { (value, label) ->
      val on = value == selected
      Text(
        label,
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
        color = if (on) colors.text else colors.muted,
        textAlign = TextAlign.Center,
        modifier =
          Modifier.then(
              if (on) Modifier.shadowS1(PillShape, colors).background(colors.surface, PillShape) else Modifier,
            )
            .clip(PillShape)
            .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(value) })
            .defaultMinSize(minHeight = 32.dp)
            .padding(horizontal = 13.dp, vertical = 7.dp),
      )
    }
  }
}

private val TappableFact = 48.dp

/** One fact about the app: a label on the left, its value on the right. With [onClick] the row is a button. */
@Composable
fun FactRow(label: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
  val colors = plainTubeColors
  val tap =
    if (onClick == null) Modifier
    else Modifier.clickable(role = Role.Button, onClick = onClick).defaultMinSize(minHeight = TappableFact)
  Column(modifier) {
    HorizontalDivider(color = colors.line)
    Row(
      Modifier.fillMaxWidth().then(tap).padding(vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
      Text(
        value,
        style = MaterialTheme.typography.bodyMedium,
        color = if (onClick == null) colors.text else colors.primary,
        textAlign = TextAlign.End,
        modifier = Modifier.weight(1f),
      )
      if (onClick != null) {
        Icon(LucideChevronRight, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
      }
    }
  }
}

/** A tinted note with a bold lead line. */
@Composable
fun LeadNote(lead: String, body: String, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  Column(modifier.fillMaxWidth().background(colors.surface2, NoteShape).padding(11.dp)) {
    Text(lead, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = colors.warn)
    Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = colors.muted)
  }
}

/** A list of points, each a bold title over a plain line. */
@Composable
fun PointList(points: List<Pair<String, String>>) {
  val colors = plainTubeColors
  Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    points.forEach { (title, body) ->
      Text(
        buildAnnotatedString {
          withStyle(SpanStyle(color = colors.text, fontWeight = FontWeight.SemiBold)) { append(title) }
          append("\n")
          append(body)
        },
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
        color = colors.muted,
      )
    }
  }
}

/** A short muted line of explanation. */
@Composable
fun SettingsNote(text: String, modifier: Modifier = Modifier) {
  Text(text, style = MaterialTheme.typography.bodyMedium, color = plainTubeColors.muted, modifier = modifier)
}

private val PipIconShape = RoundedCornerShape(12.dp)

/** The picture-in-picture switch. */
@Composable
fun PictureInPictureRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth()
      .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
      .defaultMinSize(minHeight = 52.dp)
      .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(38.dp).background(colors.primarySoft, PipIconShape), contentAlignment = Alignment.Center) {
      Icon(LucidePictureInPicture, contentDescription = null, tint = colors.onSoft, modifier = Modifier.size(20.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(
        "Picture-in-picture",
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = MaterialTheme.typography.labelLarge.fontWeight),
      )
      Text(
        "Keep watching in a small window when you leave the app.",
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
      )
    }
    PlainSwitchTrack(checked)
  }
}
