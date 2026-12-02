package com.daniakash.plaintube.components.scenes

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.ui.motion.LocalReduceMotion
import com.daniakash.plaintube.ui.motion.PARALLAX_RATE_COVER
import com.daniakash.plaintube.ui.motion.SceneCamera
import com.daniakash.plaintube.ui.motion.dpPerUnit
import com.daniakash.plaintube.ui.motion.folderOpen
import com.daniakash.plaintube.ui.motion.layerRotationX
import com.daniakash.plaintube.ui.motion.layerRotationY
import com.daniakash.plaintube.ui.motion.placeAt
import com.daniakash.plaintube.ui.motion.project
import com.daniakash.plaintube.ui.motion.rememberSceneClock
import com.daniakash.plaintube.ui.motion.rememberTilt
import com.daniakash.plaintube.ui.motion.sceneCameraDistance
import kotlin.math.sin

private val HeroHeight = 216.dp
private val HeroCamera = SceneCamera(y = 0.4f, z = 3.75f, lookY = 0.16f)
private const val OPEN = 0.85f
private const val SCROLL_CLOSE = 0.9f
private const val SCROLL_TIP = 0.35f
private const val SWAY = 0.09f
private const val SWAY_RATE = 0.5f
private const val TURN_FOLLOW = 0.7f
private const val TIP_FOLLOW = 0.22f
private const val SHADOW_DROP = 0.62f
private const val SHADOW_WIDTH = 2.3f
private const val SHADOW_SQUASH = 0.25f

/** How open the folder hero is: its opening animation [open], closed most of the way as the page scrolls [scroll]. */
fun heroFolderOpen(open: Float, scroll: Float): Float = open * (1f - scroll * SCROLL_CLOSE)

/**
 * The folder at the top of a Folder page: it opens as the page arrives, sways gently, follows the phone's tilt and
 * closes and tips back as [scroll] (0 at the top, 1 after 180 dp) grows. Decorative, so screen readers skip it.
 */
@Composable
fun FolderHeroScene(
  name: String,
  color: Color,
  detail: String,
  thumbnails: List<String>,
  scroll: () -> Float,
  modifier: Modifier = Modifier,
) {
  val reduce = LocalReduceMotion.current
  val clock = rememberSceneClock()
  val time by clock.time
  val tilt by rememberTilt(PARALLAX_RATE_COVER)
  val open = remember { Animatable(if (reduce) OPEN else 0f) }
  LaunchedEffect(Unit) { open.animateTo(OPEN, folderOpen()) }
  val unit = dpPerUnit(HeroHeight, HeroCamera.z)
  Box(modifier.fillMaxWidth().height(HeroHeight).clearAndSetSemantics {}.then(clock.tracking)) {
    Box(
      Modifier.align(Alignment.Center)
        .graphicsLayer { placeAt(HeroCamera.project(0f, -SHADOW_DROP, 0f, unit.toPx())) }
        .requiredSize(unit * SHADOW_WIDTH)
        .contactShadow(sceneTone(light = 0.2f, dark = 0.42f), SHADOW_SQUASH),
    )
    FolderModel(
      name = name,
      color = color,
      thumbnails = thumbnails,
      open = { heroFolderOpen(open.value, scroll()) },
      detail = detail,
      modifier =
        Modifier.align(Alignment.Center).requiredWidth(unit * FOLDER_UNITS).graphicsLayer {
          placeAt(HeroCamera.project(0f, 0f, 0f, unit.toPx()))
          val sway = if (reduce) 0f else sin(time * SWAY_RATE) * SWAY
          rotationY = layerRotationY(tilt.x * TURN_FOLLOW + sway)
          rotationX = layerRotationX(tilt.y * TIP_FOLLOW + scroll() * SCROLL_TIP)
          cameraDistance = sceneCameraDistance(HeroCamera, unit)
        },
    )
  }
}
