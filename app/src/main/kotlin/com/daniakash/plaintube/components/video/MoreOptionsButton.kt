package com.daniakash.plaintube.components.video

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.icons.LucideMoreVertical
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** The three-dot button that opens a video's menu. */
@Composable
fun MoreOptionsButton(videoId: String, modifier: Modifier = Modifier) {
  val openMenu = LocalVideoMenu.current
  Box(
    modifier
      .size(32.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable(role = Role.Button) { openMenu(videoId) }
      .semantics { contentDescription = "More options" },
    contentAlignment = Alignment.Center,
  ) {
    Icon(LucideMoreVertical, contentDescription = null, tint = plainTubeColors.muted, modifier = Modifier.size(19.dp))
  }
}
