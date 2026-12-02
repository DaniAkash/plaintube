package com.daniakash.plaintube.components.scenes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.daniakash.plaintube.ui.motion.LocalReduceMotion
import com.daniakash.plaintube.ui.motion.SceneCamera
import com.daniakash.plaintube.ui.motion.dpPerUnit
import com.daniakash.plaintube.ui.motion.layerRotationX
import com.daniakash.plaintube.ui.motion.layerRotationY
import com.daniakash.plaintube.ui.motion.layerRotationZ
import com.daniakash.plaintube.ui.motion.placeAt
import com.daniakash.plaintube.ui.motion.project
import com.daniakash.plaintube.ui.motion.rememberSceneClock
import com.daniakash.plaintube.ui.motion.rememberTilt
import com.daniakash.plaintube.ui.motion.sceneCameraDistance
import com.daniakash.plaintube.ui.theme.FolderColor
import com.daniakash.plaintube.ui.theme.plainTubeColors
import kotlin.math.sin

/** A folder in the hero trio: its label and colour, and where it sits in the scene (world units, radians). */
private data class HeroFolder(
  val name: String,
  val color: FolderColor,
  val detail: String,
  val x: Float,
  val y: Float,
  val z: Float,
  val ry: Float,
  val rz: Float,
)

private val HeroCamera = SceneCamera(y = 0.7f, z = 6.7f, lookY = 0.34f)
private val Trio =
  listOf(
    HeroFolder("Code", FolderColor.Sky, "12 channels", x = -0.72f, y = 0.98f, z = -1.1f, ry = 0.38f, rz = 0.05f),
    HeroFolder(
      "Kitchen",
      FolderColor.Tangerine,
      "6 channels",
      x = 0.7f,
      y = 0.74f,
      z = -0.45f,
      ry = -0.36f,
      rz = -0.05f,
    ),
    HeroFolder(
      "Curiosity",
      FolderColor.Sunflower,
      "9 channels",
      x = -0.06f,
      y = 0.08f,
      z = 0.55f,
      ry = 0.08f,
      rz = 0.012f,
    ),
  )

/** A folder model's width in world units. */
const val FOLDER_UNITS = 1.72f

private const val REST_OPEN = 0.45f
private const val BREATH = 0.22f
private const val BREATH_RATE = 0.55f
private const val BREATH_PHASE = 2.2f
private const val BOB = 0.05f
private const val BOB_RATE = 0.7f
private const val BOB_PHASE = 1.9f
private const val TURN_FOLLOW = 0.5f
private const val TIP_FOLLOW = 0.25f
private const val SHADOW_Y = -0.95f
private const val SHADOW_WIDTH = 3.8f
private const val SHADOW_SQUASH = 0.18f

/** How open hero folder [index] is at scene time [t]: breathing around 0.45, or resting there under reduced motion. */
fun heroOpen(t: Float, index: Int, reduce: Boolean): Float =
  if (reduce) REST_OPEN else REST_OPEN + sin(t * BREATH_RATE + index * BREATH_PHASE) * BREATH

/** How far hero folder [index] bobs up at scene time [t], in world units; still under reduced motion. */
fun heroBob(t: Float, index: Int, reduce: Boolean): Float =
  if (reduce) 0f else sin(t * BOB_RATE + index * BOB_PHASE) * BOB

/**
 * The welcome hero: three paper folders at different depths, bobbing and breathing open, turning with the phone's tilt.
 * Decorative, so screen readers skip it; under reduced motion it holds its resting pose.
 */
@Composable
fun HeroScene(modifier: Modifier = Modifier) {
  val reduce = LocalReduceMotion.current
  val clock = rememberSceneClock()
  val time by clock.time
  val tilt by rememberTilt()
  val colors = plainTubeColors
  BoxWithConstraints(modifier.fillMaxSize().clearAndSetSemantics {}.then(clock.tracking)) {
    val unit = dpPerUnit(maxHeight, HeroCamera.z)
    Box(
      Modifier.align(Alignment.Center)
        .requiredSize(unit * SHADOW_WIDTH, unit * SHADOW_WIDTH)
        .graphicsLayer { placeAt(HeroCamera.project(0f, SHADOW_Y, 0f, unit.toPx())) }
        .contactShadow(sceneTone(light = 0.16f, dark = 0.38f), SHADOW_SQUASH),
    )
    Trio.withIndex()
      .sortedBy { it.value.z }
      .forEach { (index, folder) ->
        FolderModel(
          name = folder.name,
          color = colors.folders.getValue(folder.color),
          thumbnails = emptyList(),
          open = { heroOpen(time, index, reduce) },
          detail = folder.detail,
          modifier =
            Modifier.align(Alignment.Center).requiredWidth(unit * FOLDER_UNITS).graphicsLayer {
              placeAt(HeroCamera.project(folder.x, folder.y + heroBob(time, index, reduce), folder.z, unit.toPx()))
              rotationY = layerRotationY(folder.ry + tilt.x * TURN_FOLLOW)
              rotationX = layerRotationX(tilt.y * TIP_FOLLOW)
              rotationZ = layerRotationZ(folder.rz)
              cameraDistance = sceneCameraDistance(HeroCamera, unit)
            },
        )
      }
  }
}
