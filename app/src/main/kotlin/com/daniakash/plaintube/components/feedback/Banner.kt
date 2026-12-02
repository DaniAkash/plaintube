package com.daniakash.plaintube.components.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.icons.LucideChevronRight
import com.daniakash.plaintube.ui.theme.plainTubeColors
import com.daniakash.plaintube.ui.theme.shadowS1

private val BannerShape = RoundedCornerShape(18.dp)

/** A full-width note above a list. [onClick] makes it a button with a chevron; [error] tints it as a problem. */
@Composable
fun Banner(
  text: AnnotatedString,
  icon: ImageVector,
  modifier: Modifier = Modifier,
  error: Boolean = false,
  onClick: (() -> Unit)? = null,
) {
  val colors = plainTubeColors
  val surface =
    if (error) Modifier.background(colors.errBg, BannerShape).border(1.dp, colors.errLine, BannerShape)
    else Modifier.shadowS1(BannerShape, colors).background(colors.surface, BannerShape)
  val tap = onClick?.let { Modifier.clickable(role = Role.Button, onClick = it) } ?: Modifier
  Row(
    modifier
      .fillMaxWidth()
      .then(surface)
      .then(tap)
      .semantics { liveRegion = LiveRegionMode.Polite }
      .padding(horizontal = 13.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val tint = if (error) colors.errFg else colors.primary
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    Text(
      text,
      style = MaterialTheme.typography.bodyMedium,
      color = if (error) colors.errFg else colors.text,
      modifier = Modifier.weight(1f),
    )
    if (onClick != null) {
      Icon(LucideChevronRight, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
  }
}
