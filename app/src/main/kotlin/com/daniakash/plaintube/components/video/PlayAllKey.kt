package com.daniakash.plaintube.components.video

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeySize
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.ui.icons.LucideListPlus
import com.daniakash.plaintube.ui.icons.LucidePlay

/** Plays a whole list. While there is a queue it says Queue all, since the list is then added to the end. */
@Composable
fun PlayAllKey(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  style: KeyStyle = KeyStyle.Default,
  size: KeySize = KeySize.Regular,
  enabled: Boolean = true,
) {
  val adds = hasQueue
  Key(
    if (adds) "Queue all" else text,
    onClick,
    modifier,
    style,
    size,
    icon = if (adds) LucideListPlus else LucidePlay,
    enabled = enabled,
  )
}
