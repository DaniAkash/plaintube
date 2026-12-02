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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.daniakash.plaintube.ui.motion.SceneCamera
import com.daniakash.plaintube.ui.motion.dpPerUnit
import com.daniakash.plaintube.ui.motion.layerRotationY
import com.daniakash.plaintube.ui.motion.placeAt
import com.daniakash.plaintube.ui.motion.project
import com.daniakash.plaintube.ui.motion.rememberSceneClock
import com.daniakash.plaintube.ui.motion.sceneCameraDistance
import kotlin.math.sin

private val ShelfHeight = 262.dp
private val ShelfCamera = SceneCamera(y = 0.7f, z = 4.7f, lookY = 0.3f)
private val ShelfCurve = CarouselCurve(spacing = 1.2f, depth = 0.85f, turn = 0.62f)
private const val FOCUS_OPEN = 0.6f
private const val FOCUS_BREATH = 0.05f
private const val FOCUS_BREATH_RATE = 1.2f
private const val FOCUS_LIFT = 0.03f
private const val SHADOW_DROP = 0.62f
private const val SHADOW_WIDTH = 2.1f
private const val SHADOW_SQUASH = 0.25f

/** How open shelf folder [index] is at scene time [t] when [focus] of it is in front (0 to 1). */
fun shelfOpen(focus: Float, t: Float, index: Int, reduce: Boolean): Float =
  focus * if (reduce) FOCUS_OPEN else FOCUS_OPEN + sin(t * FOCUS_BREATH_RATE + index) * FOCUS_BREATH

/**
 * The Folders shelf: every folder in a curved row, the focused one in front and breathing open. Drag to browse, tap the
 * front folder to open it, tap another to bring it forward. [thumbnailsOf] loads a folder's newest videos.
 */
@Composable
fun ShelfScene(
  folders: List<ShelfFolder>,
  index: Int,
  onIndex: (Int) -> Unit,
  onOpen: (Long) -> Unit,
  thumbnailsOf: suspend (Long) -> List<String>,
  modifier: Modifier = Modifier,
) {
  val clock = rememberSceneClock()
  val unit = dpPerUnit(ShelfHeight, ShelfCamera.z)
  Carousel(
    count = folders.size,
    index = index,
    onIndex = onIndex,
    label = "Folder shelf",
    modifier = modifier.fillMaxWidth().height(ShelfHeight).then(clock.tracking),
  ) { item ->
    val folder = folders[item.index]
    ShelfItem(folder, item, unit, { clock.time.floatValue }, thumbnailsOf) {
      if (item.focused) onOpen(folder.id) else onIndex(item.index)
    }
  }
}

@Composable
private fun BoxScope.ShelfItem(
  folder: ShelfFolder,
  item: CarouselItem,
  unit: Dp,
  time: () -> Float,
  thumbnailsOf: suspend (Long) -> List<String>,
  onTap: () -> Unit,
) {
  val reduce = LocalReduceMotion.current
  val thumbs by produceState(emptyList<String>(), folder.id) { value = thumbnailsOf(folder.id) }
  Box(
    Modifier.align(Alignment.Center)
      .requiredWidth(unit * FOLDER_UNITS)
      .graphicsLayer {
        val d = item.offset()
        val pose = ShelfCurve.poseAt(d)
        placeAt(ShelfCamera.project(pose.x, focusAt(d) * FOCUS_LIFT, pose.z, unit.toPx()))
        rotationY = layerRotationY(pose.turn)
        alpha = if (pose.shown) 1f else 0f
        cameraDistance = sceneCameraDistance(ShelfCamera, unit)
      }
      .clearAndSetSemantics {
        contentDescription = folder.name
        role = Role.Button
        onClick(if (item.focused) "Open folder" else "Bring forward") {
          onTap()
          true
        }
      }
      .pointerInput(onTap) { detectTapGestures { onTap() } },
  ) {
    Box(
      Modifier.align(Alignment.Center)
        .offset(y = unit * SHADOW_DROP)
        .requiredSize(unit * SHADOW_WIDTH)
        .contactShadow(sceneTone(light = 0.2f, dark = 0.42f), SHADOW_SQUASH),
    )
    FolderModel(
      name = folder.name,
      color = folder.color,
      thumbnails = thumbs,
      open = { shelfOpen(focusAt(item.offset()), time(), item.index, reduce) },
      detail = folder.detail,
    )
  }
}
