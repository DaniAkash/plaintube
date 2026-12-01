package com.daniakash.plaintube.screens.folder

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.creator.CreatorCoin
import com.daniakash.plaintube.components.folder.folderColorOf
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.ui.icons.LucidePlus
import com.daniakash.plaintube.ui.theme.plainTubeColors

/** Coins for the folder's creators: tap one to see only their videos, tap again to see everyone. */
@Composable
fun CreatorFilter(creators: List<CreatorEntity>, selected: String?, actions: FolderActions) {
  Row(
    Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    creators.forEach { creator ->
      val on = creator.id == selected
      CoinButton(
        creator.name,
        Modifier.selectable(selected = on, role = Role.Tab, onClick = { actions.onFilter(creator.id) }),
        on,
      ) {
        CreatorCoin(creator.name, plainTubeColors.folders.getValue(folderColorOf(creator.color)))
      }
    }
    CoinButton("Add or remove", Modifier.clickable(role = Role.Button, onClick = actions.onEdit), selected = false) {
      Box(Modifier.size(36.dp).background(plainTubeColors.surface3, CircleShape), contentAlignment = Alignment.Center) {
        Icon(LucidePlus, contentDescription = null, tint = plainTubeColors.text, modifier = Modifier.size(16.dp))
      }
    }
  }
}

@Composable
private fun CoinButton(label: String, modifier: Modifier, selected: Boolean, content: @Composable () -> Unit) {
  val colors = plainTubeColors
  Column(
    modifier.width(80.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Box(
      Modifier.border(2.5.dp, if (selected) colors.primary else colors.bg, CircleShape).padding(4.5.dp),
      contentAlignment = Alignment.Center,
    ) {
      content()
    }
    Text(
      label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
      color = if (selected) colors.text else colors.muted,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
