package com.daniakash.plaintube.components.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

/** Folder names stay short enough for a folder card. */
const val FOLDER_NAME_MAX = 28

private val FieldShape = RoundedCornerShape(16.dp)

/** The prototype's name input: a soft card, a primary ring when focused, and a hard [maxLength]. */
@Composable
fun NameField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  placeholder: String,
  modifier: Modifier = Modifier,
  maxLength: Int = FOLDER_NAME_MAX,
  onDone: () -> Unit = {},
  keyboard: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
) {
  val colors = plainTubeColors
  val source = remember { MutableInteractionSource() }
  val focused by source.collectIsFocusedAsState()
  val style =
    MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.text)
  BasicTextField(
    value = value,
    onValueChange = { onValueChange(it.take(maxLength)) },
    modifier = modifier.semantics { contentDescription = label },
    textStyle = style,
    singleLine = true,
    cursorBrush = SolidColor(colors.primary),
    interactionSource = source,
    keyboardOptions = keyboard.copy(imeAction = ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { onDone() }),
    decorationBox = { inner ->
      Box(
        Modifier.fillMaxWidth()
          .height(50.dp)
          .shadowS1(FieldShape, colors)
          .background(colors.surface, FieldShape)
          .border(if (focused) 2.dp else 1.5.dp, if (focused) colors.primary else colors.line2, FieldShape)
          .padding(horizontal = 15.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        if (value.isEmpty()) Text(placeholder, style = style, color = colors.faint)
        inner()
      }
    },
  )
}
