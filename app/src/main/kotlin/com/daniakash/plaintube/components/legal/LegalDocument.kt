package com.daniakash.plaintube.components.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.modules.legal.LegalBlock
import com.daniakash.plaintube.modules.legal.LegalDoc
import com.daniakash.plaintube.modules.legal.linkedText
import com.daniakash.plaintube.modules.legal.parseLegal
import com.daniakash.plaintube.modules.legal.readLegal
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** The bundled privacy policy or terms of use, drawn from the same Markdown that is published in the repository. */
@Composable
fun LegalDocument(doc: LegalDoc, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val blocks = remember(doc) { parseLegal(readLegal(context, doc)) }
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    blocks.forEach { LegalBlockText(it) }
  }
}

/** The legal text in a sheet, with a way out. */
@Composable
fun ColumnScope.LegalSheet(doc: LegalDoc, onClose: () -> Unit) {
  LegalDocument(doc)
  Key(
    "Close",
    onClick = onClose,
    style = KeyStyle.Primary,
    size = KeySize.Wide,
    modifier = Modifier.padding(top = 16.dp),
  )
}

@Composable
private fun LegalBlockText(block: LegalBlock) {
  val colors = plainTubeColors
  val type = MaterialTheme.typography
  when (block) {
    is LegalBlock.Heading ->
      Text(
        block.text,
        style = if (block.level == 1) type.titleLarge else type.labelLarge,
        color = colors.text,
        modifier = Modifier.semantics { heading() }.padding(top = if (block.level == 1) 0.dp else 8.dp),
      )
    is LegalBlock.Paragraph ->
      Text(linkedString(block.text, colors.primary), style = type.bodyMedium, color = colors.muted)
    is LegalBlock.Bullet ->
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("•", style = type.bodyMedium, color = colors.muted)
        Text(linkedString(block.text, colors.primary), style = type.bodyMedium, color = colors.muted)
      }
  }
}

/** [line] with its `[text](url)` links made tappable and drawn in [linkColor]. */
fun linkedString(line: String, linkColor: Color): AnnotatedString {
  val parsed = linkedText(line)
  val style = TextLinkStyles(SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold))
  return buildAnnotatedString {
    append(parsed.text)
    parsed.links.forEach { addLink(LinkAnnotation.Url(it.url, style), it.start, it.end) }
  }
}
