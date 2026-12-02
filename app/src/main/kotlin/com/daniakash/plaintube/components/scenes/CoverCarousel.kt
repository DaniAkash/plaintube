package com.daniakash.plaintube.components.scenes

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.motion.LocalReduceMotion
import com.daniakash.plaintube.ui.motion.PARALLAX_RATE_COVER
import com.daniakash.plaintube.ui.motion.SceneCamera
import com.daniakash.plaintube.ui.motion.dpPerUnit
import com.daniakash.plaintube.ui.motion.layerRotationX
import com.daniakash.plaintube.ui.motion.layerRotationY
import com.daniakash.plaintube.ui.motion.placeAt
import com.daniakash.plaintube.ui.motion.project
import com.daniakash.plaintube.ui.motion.rememberSceneClock
import com.daniakash.plaintube.ui.motion.rememberTilt
import com.daniakash.plaintube.ui.motion.sceneCameraDistance
import kotlin.math.sin

/** One playlist on the cover carousel: its first videos for the cover and how many it holds. */
data class CarouselCover(val id: String, val name: String, val videoIds: List<String>, val count: Int)

private val CoversHeight = 262.dp
private val CoversCamera = SceneCamera(y = 0.38f, z = 3.75f, lookY = 0.1f)
private val CoversCurve = CarouselCurve(spacing = 2.55f, depth = 1.5f, turn = 0.5f)
private const val COVER_UNITS = 2.32f
private const val BACK_SCALE = 0.78f
private const val FOCUS_GROWTH = 0.22f
private const val FOCUS_LIFT = 0.05f
private const val TURN_FOLLOW = 0.42f
private const val TIP_FOLLOW = 0.22f
private const val SWAY = 0.07f
private const val SWAY_RATE = 0.5f
private const val NOD = 0.04f
private const val NOD_SWING = 0.025f
private const val NOD_RATE = 0.7f
private const val SHADOW_DROP = 0.88f
private const val SHADOW_WIDTH = 2.7f
private const val SHADOW_SQUASH = 0.25f
private const val SHEEN_LIGHT = 0.34f
private const val SHEEN_DARK = 0.2f

/** A cover's scale on the carousel: full size in front, 78% one place out. */
fun coverScale(focus: Float): Float = BACK_SCALE + FOCUS_GROWTH * focus

/**
 * The cover's turn about y and x (radians) for [focus], phone [tilt] and scene time [t]; no sway under reduced motion.
 */
fun coverSway(focus: Float, tiltX: Float, tiltY: Float, t: Float, reduce: Boolean): Pair<Float, Float> {
  val sway = if (reduce) 0f else sin(t * SWAY_RATE) * SWAY
  val nod = if (reduce) 0f else NOD + sin(t * NOD_RATE) * NOD_SWING
  return focus * (tiltX * TURN_FOLLOW + sway) to focus * (tiltY * TIP_FOLLOW - nod)
}

/** How a cover scene draws: the camera, the world unit and the live tilt and clock. */
internal data class CoverLook(
  val camera: SceneCamera,
  val unit: Dp,
  val tilt: () -> Pair<Float, Float>,
  val time: () -> Float,
)

/** Turns and lifts a cover's slab for [focus], as the prototype's cover tilt does. */
internal fun GraphicsLayerScope.swayCover(look: CoverLook, focus: Float, reduce: Boolean) {
  val (tx, ty) = look.tilt()
  val (ry, rx) = coverSway(focus, tx, ty, look.time(), reduce)
  rotationY = layerRotationY(ry)
  rotationX = layerRotationX(rx)
  translationY = -focus * FOCUS_LIFT * look.unit.toPx()
  cameraDistance = sceneCameraDistance(look.camera, look.unit)
}

/** The cover slab with its sheen, swaying for [focus]. */
@Composable
internal fun BoxScope.SwayingCover(cover: CarouselCover, look: CoverLook, focus: () -> Float, modifier: Modifier) {
  val reduce = LocalReduceMotion.current
  val tone = sceneTone(light = SHEEN_LIGHT, dark = SHEEN_DARK)
  Box(
    Modifier.align(Alignment.Center)
      .offset(y = look.unit * SHADOW_DROP)
      .requiredSize(look.unit * SHADOW_WIDTH)
      .contactShadow(sceneTone(light = 0.15f, dark = 0.42f), SHADOW_SQUASH),
  )
  CoverSlab(
    cover.videoIds,
    cover.count,
    modifier.align(Alignment.Center).requiredWidth(look.unit * COVER_UNITS).graphicsLayer {
      swayCover(look, focus(), reduce)
    },
    sheen = { if (reduce) SHEEN_PARKED else sheenOffset(look.time()) },
    sheenAlpha = { focus() * tone },
  )
}

/**
 * The Playlists carousel: every playlist's cover in a wide curve, the focused one in front, swaying with a sheen across
 * its frame. Drag to browse, tap the front cover to open it, another to bring it forward.
 */
@Composable
fun CoverCarousel(
  covers: List<CarouselCover>,
  index: Int,
  onIndex: (Int) -> Unit,
  onOpen: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clock = rememberSceneClock()
  val tilt = rememberTilt(PARALLAX_RATE_COVER)
  val unit = dpPerUnit(CoversHeight, CoversCamera.z)
  val look = CoverLook(CoversCamera, unit, { tilt.value.x to tilt.value.y }, { clock.time.floatValue })
  Carousel(
    count = covers.size,
    index = index,
    onIndex = onIndex,
    label = "Playlist covers",
    modifier = modifier.fillMaxWidth().height(CoversHeight).then(clock.tracking),
  ) { item ->
    val cover = covers[item.index]
    val onTap = { if (item.focused) onOpen(cover.id) else onIndex(item.index) }
    Box(
      Modifier.align(Alignment.Center)
        .requiredWidth(unit * COVER_UNITS)
        .graphicsLayer {
          val d = item.offset()
          val pose = CoversCurve.poseAt(d)
          placeAt(CoversCamera.project(pose.x, 0f, pose.z, unit.toPx()))
          scaleX *= coverScale(focusAt(d))
          scaleY *= coverScale(focusAt(d))
          rotationY = layerRotationY(pose.turn)
          alpha = if (pose.shown) 1f else 0f
          cameraDistance = sceneCameraDistance(CoversCamera, unit)
        }
        .clearAndSetSemantics {
          contentDescription = cover.name
          role = Role.Button
          onClick(if (item.focused) "Open playlist" else "Bring forward") {
            onTap()
            true
          }
        }
        .pointerInput(onTap) { detectTapGestures { onTap() } },
    ) {
      SwayingCover(cover, look, { focusAt(item.offset()) }, Modifier)
    }
  }
}
