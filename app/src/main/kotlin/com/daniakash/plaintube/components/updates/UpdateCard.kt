package com.daniakash.plaintube.components.updates

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.modules.updates.UpdateManifest
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val CardShape = RoundedCornerShape(18.dp)
private const val NOTE_LINES = 3

/** Says above Home's feed that a newer PlainTube is out. */
@Composable
fun UpdateCard(update: UpdateManifest, onGet: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
  val colors = plainTubeColors
  Column(
    modifier.fillMaxWidth().shadowS1(CardShape, colors).background(colors.surface, CardShape).padding(14.dp),
  ) {
    Text(
      "PlainTube ${update.versionName} is out",
      style = MaterialTheme.typography.titleSmall,
      color = colors.text,
      modifier = Modifier.semantics { heading() },
    )
    if (update.notes.isNotEmpty()) {
      Text(
        update.notes.joinToString(" ") { it.trimEnd('.') + "." },
        style = MaterialTheme.typography.bodyMedium,
        color = colors.muted,
        maxLines = NOTE_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 4.dp),
      )
    }
    FlowRow(
      Modifier.padding(top = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Key("Get update", onClick = onGet, style = KeyStyle.Primary, size = KeySize.Small)
      Key("Later", onClick = onLater, size = KeySize.Small)
    }
  }
}
