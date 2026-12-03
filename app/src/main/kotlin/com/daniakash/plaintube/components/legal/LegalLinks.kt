package com.daniakash.plaintube.components.legal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.modules.handoff.openInBrowser
import com.daniakash.plaintube.modules.legal.GOOGLE_PRIVACY_URL
import com.daniakash.plaintube.modules.legal.LegalDoc
import com.daniakash.plaintube.modules.legal.YOUTUBE_TERMS_URL
import com.daniakash.plaintube.ui.icons.LucideExternalLink
import com.daniakash.plaintube.ui.icons.LucideScale
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val TileIconShape = RoundedCornerShape(15.dp)

/** PlainTube's privacy policy and terms open in a sheet; YouTube's Terms and Google's policy open in the browser. */
@Composable
fun LegalLinks(onOpen: (LegalDoc) -> Unit, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  Column(modifier.fillMaxWidth()) {
    LinkTile(LucideScale, "PlainTube privacy policy", null) { onOpen(LegalDoc.Privacy) }
    LinkTile(LucideScale, "PlainTube terms of use", null) { onOpen(LegalDoc.Terms) }
    LinkTile(LucideExternalLink, "YouTube Terms of Service", "youtube.com/t/terms") {
      openInBrowser(context, YOUTUBE_TERMS_URL)
    }
    LinkTile(LucideExternalLink, "Google Privacy Policy", "google.com/policies/privacy") {
      openInBrowser(context, GOOGLE_PRIVACY_URL)
    }
  }
}

/** A tappable row with a soft icon tile, a title and an optional detail of up to [detailLines] lines. */
@Composable
fun LinkTile(icon: ImageVector, title: String, detail: String?, detailLines: Int = 1, onClick: () -> Unit) {
  val colors = plainTubeColors
  Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(44.dp).background(colors.primarySoft, TileIconShape), contentAlignment = Alignment.Center) {
      Icon(icon, contentDescription = null, tint = colors.onSoft, modifier = Modifier.size(22.dp))
    }
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.labelLarge, color = colors.text)
      if (detail != null) {
        Text(
          detail,
          style = MaterialTheme.typography.bodySmall,
          color = colors.muted,
          maxLines = detailLines,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
