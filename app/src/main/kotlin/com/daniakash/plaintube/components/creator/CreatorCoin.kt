package com.daniakash.plaintube.components.creator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.ui.theme.displayStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val Shine = Color(0x8CFFFFFF)
private val Ring = Color(0x59FFFFFF)
private val CoinShadow = Color(0x59281808)
private const val HIGHLIGHT_X = 0.34f
private const val HIGHLIGHT_Y = 0.28f
private const val HIGHLIGHT_STOP = 0.55f
private const val TEXT_RATIO = 0.36f

/** Up to two letters for a creator's coin: the first letters of the first two words, or the first two letters. */
fun initials(name: String): String {
  val words = name.replace(Regex("[^\\p{L}\\p{N} ]"), "").split(Regex("\\s+")).filter { it.isNotEmpty() }
  val first = words.firstOrNull() ?: return "?"
  val second = words.getOrNull(1)?.take(1) ?: first.drop(1).take(1)
  return (first.take(1) + second).uppercase().take(2)
}

/** A creator's coin: their colour, a soft highlight and their initials. */
@Composable
fun CreatorCoin(name: String, color: Color, modifier: Modifier = Modifier, size: Dp = 36.dp) {
  Box(
    modifier
      .size(size)
      .dropShadow(
        CircleShape,
        Shadow(radius = 10.dp, color = CoinShadow, spread = (-4).dp, offset = DpOffset(0.dp, 4.dp)),
      )
      .background(color, CircleShape)
      .drawBehind {
        drawCircle(
          Brush.radialGradient(
            0f to Shine,
            HIGHLIGHT_STOP to Color.Transparent,
            center = Offset(this.size.width * HIGHLIGHT_X, this.size.height * HIGHLIGHT_Y),
            radius = this.size.width,
          ),
        )
      }
      .border(if (size > 40.dp) 3.dp else 2.dp, Ring, CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      initials(name),
      style = displayStyle(weight = 800, size = size.value * TEXT_RATIO, lineHeight = 1f, tracking = 0.sp),
      color = plainTubeColors.folderInk,
      maxLines = 1,
    )
  }
}
