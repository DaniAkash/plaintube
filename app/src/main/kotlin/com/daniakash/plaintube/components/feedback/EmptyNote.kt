package com.daniakash.plaintube.components.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val EmptyShape = RoundedCornerShape(20.dp)

/** A quiet card that explains an empty list. */
@Composable
fun EmptyNote(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  content: (@Composable () -> Unit)? = null,
) {
  val colors = plainTubeColors
  Column(
    modifier
      .fillMaxWidth()
      .shadowS1(EmptyShape, colors)
      .background(colors.surface, EmptyShape)
      .padding(horizontal = 16.dp, vertical = 22.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp), textAlign = TextAlign.Center)
    Text(
      body,
      style = MaterialTheme.typography.bodyMedium,
      color = colors.muted,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp),
    )
    if (content != null) Box(Modifier.padding(top = 14.dp)) { content() }
  }
}
