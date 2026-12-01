package com.daniakash.plaintube.components.folder

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.ui.motion.PerspectiveFolderCard
import com.daniakash.plaintube.ui.motion.cameraDistanceFor
import com.daniakash.plaintube.ui.theme.BodyFamily
import com.daniakash.plaintube.ui.theme.FolderTitleStyle
import com.daniakash.plaintube.ui.theme.plainTubeColors

private val BackShade = Color(0xFF5A3A1C)
private val CardPaper = Color(0xFFFFFAF3)
private val CardShadow = Color(0x401E1208)
private val FrontShadow = Color(0x73281808)
private val FrontShape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
private val CardShape = RoundedCornerShape(9.dp)

/** A folder's aspect: a little wider than tall. */
const val FOLDER_ASPECT = 1.18f

/** How much of the folder the front flap covers. */
private const val FRONT_HEIGHT = 0.6f
private const val BACK_TOP = 0.09f
private const val TAB_WIDTH = 0.44f
private const val TAB_RISE = 0.13f
private const val TAB_HEIGHT = 0.18f
private const val BACK_MIX = 0.26f
private const val FRONT_MIX = 0.18f
private const val CARDS_BOTTOM = 0.71f
private const val CARDS_HEIGHT = 0.56f
private const val CARDS_WIDTH = 0.84f
private val BottomEdge = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)

/** The flap's resting tilt toward the viewer, in degrees. */
const val FLAP_REST = -9f

/** Text sizes for a folder card; sort targets use smaller ones. */
data class FolderText(val title: TextUnit, val detail: TextUnit, val padding: Dp, val frontHeight: Float = FRONT_HEIGHT)

val RegularFolderText = FolderText(title = 15.sp, detail = 11.5.sp, padding = 12.dp)

/** The smaller cards the sort deck files into. */
val TargetFolderText = FolderText(title = 12.5.sp, detail = 10.5.sp, padding = 8.dp, frontHeight = 0.64f)

/**
 * The prototype's paper folder: a back panel with a tab, two cards peeking out, and a front flap tipped toward the
 * viewer. [cards] draws inside the card area; empty cards are cream paper.
 */
@Composable
fun FolderCard(
  name: String,
  color: Color,
  modifier: Modifier = Modifier,
  detail: String? = null,
  flap: Float = FLAP_REST,
  cardLift: Float = 0f,
  text: FolderText = RegularFolderText,
  blank: Boolean = false,
  cards: (@Composable BoxScope.(index: Int) -> Unit)? = null,
) {
  FolderBody(name, color, modifier, detail, { flap }, { cardLift }, text, blank, cards)
}

/** [FolderCard] with its flap and card lift read at draw time, so scenes can move them every frame. */
@Composable
internal fun FolderBody(
  name: String,
  color: Color,
  modifier: Modifier,
  detail: String?,
  flap: () -> Float,
  cardLift: () -> Float,
  text: FolderText,
  blank: Boolean,
  cards: (@Composable BoxScope.(index: Int) -> Unit)?,
) {
  val colors = plainTubeColors
  Box(modifier.aspectRatio(FOLDER_ASPECT)) {
    FolderBack(if (blank) colors.surface3 else lerp(color, BackShade, BACK_MIX), Modifier.fillMaxSize())
    if (!blank) FolderCards(cardLift, cards)
    FolderFront(
      name = name,
      detail = detail,
      fill =
        if (blank) SolidColor(colors.surface)
        else Brush.verticalGradient(listOf(lerp(color, Color.White, FRONT_MIX), color)),
      ink = if (blank) colors.text else colors.folderInk,
      border = if (blank) colors.line2 else null,
      text = text,
      modifier =
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(text.frontHeight).graphicsLayer {
          rotationX = flap()
          transformOrigin = BottomEdge
          cameraDistance = cameraDistanceFor(PerspectiveFolderCard)
        },
    )
  }
}

@Composable
private fun FolderBack(back: Color, modifier: Modifier) {
  Canvas(modifier) {
    val top = size.height * BACK_TOP
    val body = size.height - top
    val small = CornerRadius(8.dp.toPx())
    val big = CornerRadius(16.dp.toPx())
    val path =
      Path().apply {
        addRoundRect(RoundRect(0f, top, size.width, size.height, small, big, big, big))
        val tabTop = top - body * TAB_RISE
        addRoundRect(
          RoundRect(
            left = 0f,
            top = tabTop,
            right = size.width * TAB_WIDTH,
            bottom = tabTop + body * TAB_HEIGHT,
            topLeftCornerRadius = CornerRadius(10.dp.toPx()),
            topRightCornerRadius = CornerRadius(14.dp.toPx()),
            bottomRightCornerRadius = CornerRadius.Zero,
            bottomLeftCornerRadius = CornerRadius.Zero,
          ),
        )
      }
    drawPath(path, back)
  }
}

private val CardTilts = listOf(-4f to -0.03f, 3f to 0.02f)

@Composable
private fun BoxScope.FolderCards(lift: () -> Float, cards: (@Composable BoxScope.(Int) -> Unit)?) {
  Box(
    Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(CARDS_BOTTOM).graphicsLayer {
      translationY = size.height * lift()
    },
  ) {
    CardTilts.forEachIndexed { i, (rotate, shift) ->
      Box(
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth(CARDS_WIDTH)
          .fillMaxHeight(CARDS_HEIGHT / CARDS_BOTTOM)
          .graphicsLayer {
            rotationZ = rotate
            translationY = size.height * shift
          }
          .dropShadow(CardShape, Shadow(radius = 10.dp, color = CardShadow, offset = DpOffset(0.dp, 4.dp)))
          .background(CardPaper, CardShape)
          .padding(3.dp),
      ) {
        cards?.invoke(this, i)
      }
    }
  }
}

@Composable
private fun FolderFront(
  name: String,
  detail: String?,
  fill: Brush,
  ink: Color,
  border: Color?,
  text: FolderText,
  modifier: Modifier,
) {
  Column(
    modifier
      // A blurred dropShadow on the tilted flap stopped the whole window from drawing on an API 37 emulator.
      .shadow(elevation = 10.dp, shape = FrontShape, ambientColor = FrontShadow, spotColor = FrontShadow)
      .background(fill, FrontShape)
      .then(if (border != null) Modifier.border(1.5.dp, border, FrontShape) else Modifier)
      .padding(horizontal = text.padding, vertical = 9.dp),
    verticalArrangement = Arrangement.Bottom,
  ) {
    Text(
      name,
      style =
        FolderTitleStyle.copy(fontSize = text.title, lineHeight = text.title * 1.12f, fontWeight = FontWeight.Bold),
      color = ink,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
    if (detail != null) {
      Text(
        detail,
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = text.detail,
        color = ink.copy(alpha = 0.75f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp),
      )
    }
  }
}
