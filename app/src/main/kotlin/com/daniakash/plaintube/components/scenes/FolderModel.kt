package com.daniakash.plaintube.components.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.daniakash.plaintube.components.folder.FolderBody
import com.daniakash.plaintube.components.folder.RegularFolderText
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.thumbnailUrl
import com.daniakash.plaintube.ui.motion.degrees
import com.daniakash.plaintube.ui.theme.plainTubeColors

private const val FLAP_CLOSED = 0.1f
private const val FLAP_SWING = 0.38f
private const val CARD_RISE = 0.21f
private val ThumbShape = RoundedCornerShape(6.dp)

/** How many thumbnails a folder model shows on its cards. */
const val FOLDER_MODEL_THUMBS = 2

/** The flap's tilt toward the viewer, in degrees, for a folder [open] from 0 (closed) to 1, as in the 3D model. */
fun flapAngle(open: Float): Float = -degrees(FLAP_CLOSED + open * FLAP_SWING)

/** How far the cards rise out of an [open] folder, as a share of the card area's height (negative is up). */
fun cardRise(open: Float): Float = -open * CARD_RISE

/**
 * The 2.5D folder every scene uses: the paper folder with its flap opening by [open] (read at draw time, so it can move
 * every frame without recomposing) and the folder's newest [thumbnails] whole on its cards.
 */
@Composable
fun FolderModel(
  name: String,
  color: Color,
  thumbnails: List<String>,
  open: () -> Float,
  modifier: Modifier = Modifier,
  detail: String? = null,
) {
  FolderBody(
    name = name,
    color = color,
    modifier = modifier,
    detail = detail,
    flap = { flapAngle(open()) },
    cardLift = { cardRise(open()) },
    text = RegularFolderText,
    blank = false,
    cards = { index -> thumbnails.getOrNull(FOLDER_MODEL_THUMBS - 1 - index)?.let { CardThumb(it) } },
  )
}

@Composable
private fun BoxScope.CardThumb(videoId: String) {
  AsyncImage(
    model = thumbnailUrl(videoId, ThumbQuality.Medium),
    contentDescription = null,
    contentScale = ContentScale.Fit,
    modifier = Modifier.fillMaxSize().clip(ThumbShape).background(plainTubeColors.surface3, ThumbShape),
  )
}
