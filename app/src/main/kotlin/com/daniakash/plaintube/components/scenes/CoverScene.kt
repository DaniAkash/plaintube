package com.daniakash.plaintube.components.scenes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.daniakash.plaintube.components.playlist.COVER_SLOTS
import com.daniakash.plaintube.components.video.ThumbQuality
import com.daniakash.plaintube.components.video.thumbnailUrl
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.motion.LocalReduceMotion
import com.daniakash.plaintube.ui.motion.PARALLAX_RATE_COVER
import com.daniakash.plaintube.ui.motion.Power2In
import com.daniakash.plaintube.ui.motion.Power2Out
import com.daniakash.plaintube.ui.motion.SceneCamera
import com.daniakash.plaintube.ui.motion.coverPop
import com.daniakash.plaintube.ui.motion.dpPerUnit
import com.daniakash.plaintube.ui.motion.layerRotationX
import com.daniakash.plaintube.ui.motion.layerRotationY
import com.daniakash.plaintube.ui.motion.layerRotationZ
import com.daniakash.plaintube.ui.motion.placeAt
import com.daniakash.plaintube.ui.motion.project
import com.daniakash.plaintube.ui.motion.rememberSceneClock
import com.daniakash.plaintube.ui.motion.rememberTilt
import com.daniakash.plaintube.ui.motion.sceneCameraDistance
import com.daniakash.plaintube.ui.motion.seg

private val OneCamera = SceneCamera(y = 0.38f, z = 3.55f, lookY = 0.1f)
private const val POP_FROM = 0.93f
private const val FLIGHT_SECONDS = 0.58f
private const val MOVE_SECONDS = 0.5f
private const val FADE_AT = 0.38f
private const val FADE_SECONDS = 0.2f
private const val FLYER_W = 1f
private const val FLYER_H = 0.5625f
private const val MS_PER_SECOND = 1000

/** A thumbnail flying onto the cover (a video was added) or off it (one was removed). */
data class CoverFlight(val videoId: String, val adding: Boolean, val serial: Int)

/** Which video the change from [before] to [after] added or removed, if one did. */
fun coverChange(before: List<String>, after: List<String>): Pair<String, Boolean>? =
  after.firstOrNull { it !in before }?.let { it to true } ?: before.firstOrNull { it !in after }?.let { it to false }

/** A point or a turn in a scene, in world units or radians. */
data class Vec3(val x: Float, val y: Float, val z: Float)

/** A flyer's place in its flight: where it is, its turn, its scale and opacity. */
data class FlyerPose(val at: Vec3, val turn: Vec3, val scale: Float, val alpha: Float)

private val PowerOneOut = Easing { t -> 1f - (1f - t) * (1f - t) }

private fun mix(from: Vec3, to: Vec3, k: Float) =
  Vec3(lerp(from.x, to.x, k), lerp(from.y, to.y, k), lerp(from.z, to.z, k))

private val AddFrom = Vec3(x = 1.9f, y = 1.3f, z = 1f)
private val AddTo = Vec3(x = 0f, y = 0f, z = 0.3f)
private val AddTurn = Vec3(x = -0.5f, y = -0.7f, z = 0.45f)
private val RemoveFrom = Vec3(x = 0f, y = 0f, z = 0.4f)
private val RemoveTo = Vec3(x = -1.8f, y = -1.1f, z = 1f)
private val RemoveTurn = Vec3(x = 0f, y = 0f, z = -0.6f)
private val Flat = Vec3(x = 0f, y = 0f, z = 0f)
private const val ADD_SCALE = 0.4f
private const val REMOVE_SCALE = 0.7f

/**
 * The prototype's flyer at [t] seconds: in from the top right onto the cover, or out to the bottom left, then fading.
 */
fun flyerPose(t: Float, adding: Boolean): FlyerPose {
  val move = seg(t, 0f, MOVE_SECONDS, if (adding) Power2In else Power2Out)
  val turn = seg(t, 0f, MOVE_SECONDS, PowerOneOut)
  val alpha = 1f - seg(t, FADE_AT, FADE_SECONDS)
  return if (adding) {
    FlyerPose(mix(AddFrom, AddTo, move), mix(AddTurn, Flat, turn), lerp(1f, ADD_SCALE, turn), alpha)
  } else {
    FlyerPose(mix(RemoveFrom, RemoveTo, move), mix(Flat, RemoveTurn, turn), lerp(1f, REMOVE_SCALE, turn), alpha)
  }
}

/**
 * A playlist's cover as a slab that sways with a sheen across its frame. [videoIds] is the whole playlist in order; the
 * cover shows the first few. When a video is added a thumbnail flies onto it and the cover pops; when one is removed it
 * flies off; reordering moves nothing. Under reduced motion the cover just changes in place.
 */
@Composable
fun CoverScene(videoIds: List<String>, count: Int, height: Dp, modifier: Modifier = Modifier) {
  val reduce = LocalReduceMotion.current
  val clock = rememberSceneClock()
  val tilt = rememberTilt(PARALLAX_RATE_COVER)
  val unit = dpPerUnit(height, OneCamera.z)
  val look = CoverLook(OneCamera, unit, { tilt.value.x to tilt.value.y }, { clock.time.floatValue })
  val pop = remember { Animatable(1f) }
  var flight by remember { mutableStateOf<CoverFlight?>(null) }
  var shown by remember { mutableStateOf(videoIds) }
  // The flyer and pop play when the playlist's videos change, so they start from the data rather than a handler.
  LaunchedEffect(videoIds) {
    val change = coverChange(shown, videoIds)
    shown = videoIds
    if (change == null || reduce) return@LaunchedEffect
    flight = CoverFlight(change.first, change.second, (flight?.serial ?: 0) + 1)
    pop.snapTo(POP_FROM)
    pop.animateTo(1f, coverPop(adding = change.second))
  }
  Box(
    modifier.fillMaxWidth().height(height).then(clock.tracking).clearAndSetSemantics {
      contentDescription =
        if (count > 0) "Playlist cover, ${plural(count, "video")}" else "Playlist cover, no videos yet"
    },
  ) {
    val cover = CarouselCover(id = "", name = "", videoIds = videoIds.take(COVER_SLOTS), count = count)
    SwayingCover(
      cover,
      look,
      { 1f },
      Modifier.graphicsLayer {
        scaleX = pop.value
        scaleY = pop.value
      },
    )
    flight?.let { Flyer(it, unit) { flight = null } }
  }
}

@Composable
private fun BoxScope.Flyer(flight: CoverFlight, unit: Dp, onLanded: () -> Unit) {
  val time = remember(flight) { Animatable(0f) }
  LaunchedEffect(flight) {
    time.animateTo(FLIGHT_SECONDS, tween((FLIGHT_SECONDS * MS_PER_SECOND).toInt(), easing = LinearEasing))
    onLanded()
  }
  AsyncImage(
    model = thumbnailUrl(flight.videoId, ThumbQuality.Medium),
    contentDescription = null,
    contentScale = ContentScale.Fit,
    modifier =
      Modifier.align(Alignment.Center).requiredSize(unit * FLYER_W, unit * FLYER_H).graphicsLayer {
        val pose = flyerPose(time.value, flight.adding)
        placeAt(OneCamera.project(pose.at.x, pose.at.y + OneCamera.lookY, pose.at.z, unit.toPx()))
        scaleX *= pose.scale
        scaleY *= pose.scale
        rotationX = layerRotationX(pose.turn.x)
        rotationY = layerRotationY(pose.turn.y)
        rotationZ = layerRotationZ(pose.turn.z)
        alpha = pose.alpha
        cameraDistance = sceneCameraDistance(OneCamera, unit)
      },
  )
}
