package com.daniakash.plaintube.components.scenes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.components.creator.initials
import com.daniakash.plaintube.modules.takeout.TakeoutCreator
import com.daniakash.plaintube.modules.takeout.TakeoutFile
import com.daniakash.plaintube.modules.takeout.TakeoutKind
import com.daniakash.plaintube.modules.takeout.coinColor
import com.daniakash.plaintube.ui.format.plural
import com.daniakash.plaintube.ui.motion.layerRotationX
import com.daniakash.plaintube.ui.motion.layerRotationZ
import com.daniakash.plaintube.ui.motion.placeAt
import com.daniakash.plaintube.ui.theme.BodyFamily
import com.daniakash.plaintube.ui.theme.FolderColor
import com.daniakash.plaintube.ui.theme.FolderInk
import com.daniakash.plaintube.ui.theme.FolderTitleStyle
import com.daniakash.plaintube.ui.theme.MonoFamily
import com.daniakash.plaintube.ui.theme.plainTubeColors
import kotlin.math.cos
import kotlin.math.sin

private const val BOX_W = 1.9f
private const val BOX_H = 0.62f
private const val BOX_D = 1.3f
private const val LID_W = BOX_W + 0.06f
private const val LID_D = BOX_D + 0.06f
private const val FILE_W = 1.86f
private const val FILE_H = 0.4f
private const val COIN_SIZE = 0.34f
private const val FLOOR_RADIUS = 2.7f
private const val FLOOR_MID = 0.55f
private const val TAG_W = 1.5f
private const val TAG_H = 0.4f
private const val FLOOR_CENTRE = 0.34f * 2.2f * 0.62f
private const val FLOOR_EDGE = 0.34f * 0.62f
private const val LID_LIFT = 0.03f
private const val TAG_TEXT = 0.156f
private const val TAG_TOP = 0.08f
private const val FILE_RADIUS = 0.05f
private const val FILE_PAD_X = 0.06f
private const val FILE_PAD_Y = 0.03f
private const val FILE_NAME_TEXT = 0.12f
private const val FILE_ROWS_TEXT = 0.095f
private const val FILE_ROWS_ALPHA = 0.7f
private const val COIN_TEXT = 0.15f
private val BoxBody = Color(0xFFFFC94A)
private val BoxInside = Color(0xFFC9952B)
private val BoxLid = Color(0xFFF5B83A)
private val LidUnder = Color(0xFFD99A26)
private val BackWall = Color(0xFFE9B43F)
private val SideWall = Color(0xFFDDA637)
private const val WALL = 0.05f
private val FloorInk = Color(0xFF28180A)

/**
 * The Takeout box opening: it hops, the lid swings back, up to seven of the export's files rise out into a stack and up
 * to 28 creator coins spin out onto the floor in rows. [time] is the timeline in seconds. Decorative.
 */
@Composable
fun UnpackScene(files: List<TakeoutFile>, creators: List<TakeoutCreator>, time: () -> Float, modifier: Modifier) {
  val shown = files.take(UNPACK_FILES)
  val coins = creators.take(UNPACK_COINS)
  BoxWithConstraints(modifier.clearAndSetSemantics {}) {
    val camera = unpackCamera(constraints.maxHeight.toFloat())
    val unit = with(LocalDensity.current) { camera.unitPx.toDp() }
    Canvas(Modifier.fillMaxSize()) { translate(center.x, center.y) { drawBack(camera, time()) } }
    shown.forEachIndexed { i, file -> FileCard(file, unit, camera) { fileAt(time(), i, shown.size) } }
    Canvas(Modifier.fillMaxSize()) { translate(center.x, center.y) { drawFront(camera, time()) } }
    TakeoutTag(unit, camera, time)
    coins.forEachIndexed { i, creator -> Coin(creator, unit, camera) { coinAt(time(), i, shown.size) } }
  }
}

private fun quad(camera: UnpackCamera, vararg corners: Vec3): Path =
  Path().apply {
    corners.forEachIndexed { i, c ->
      val p = camera.project(c)
      if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
  }

private fun DrawScope.drawBack(camera: UnpackCamera, t: Float) {
  val ground = camera.project(Vec3(0f, 0f, 0f))
  val near = camera.project(Vec3(0f, 0f, FLOOR_RADIUS))
  val far = camera.project(Vec3(0f, 0f, -FLOOR_RADIUS))
  val radius = FLOOR_RADIUS * camera.unitPx * ground.scale
  scale(1f, (near.y - far.y) / 2f / radius, pivot = Offset(ground.x, ground.y)) {
    drawCircle(
      Brush.radialGradient(
        0f to FloorInk.copy(alpha = FLOOR_CENTRE),
        FLOOR_MID to FloorInk.copy(alpha = FLOOR_EDGE),
        1f to Color.Transparent,
        center = Offset(ground.x, ground.y),
        radius = radius,
      ),
      radius = radius,
      center = Offset(ground.x, ground.y),
    )
  }
  val hop = boxHop(t)
  val w = BOX_W / 2f
  val d = BOX_D / 2f
  val top = BOX_H + hop
  val floor = WALL + hop
  drawPath(quad(camera, Vec3(-w, top, -d), Vec3(w, top, -d), Vec3(w, top, d), Vec3(-w, top, d)), BoxInside)
  drawPath(quad(camera, Vec3(-w, top, -d), Vec3(w, top, -d), Vec3(w, floor, -d), Vec3(-w, floor, -d)), BackWall)
  listOf(-w, w).forEach { x ->
    drawPath(quad(camera, Vec3(x, top, -d), Vec3(x, top, d), Vec3(x, floor, d), Vec3(x, floor, -d)), SideWall)
  }
  val turn = lidTurn(t)
  val reach = Vec3(0f, -LID_D * sin(turn), LID_D * cos(turn))
  val hinge = Vec3(0f, top + LID_LIFT, -d)
  val lw = LID_W / 2f
  val lid =
    quad(
      camera,
      Vec3(-lw, hinge.y, hinge.z),
      Vec3(lw, hinge.y, hinge.z),
      Vec3(lw, hinge.y + reach.y, hinge.z + reach.z),
      Vec3(-lw, hinge.y + reach.y, hinge.z + reach.z),
    )
  drawPath(lid, if (cos(turn) < 0f) LidUnder else BoxLid)
}

private fun DrawScope.drawFront(camera: UnpackCamera, t: Float) {
  val hop = boxHop(t)
  val w = BOX_W / 2f
  val d = BOX_D / 2f
  drawPath(
    quad(camera, Vec3(-w, hop, d), Vec3(w, hop, d), Vec3(w, BOX_H + hop, d), Vec3(-w, BOX_H + hop, d)),
    BoxBody,
  )
}

@Composable
private fun BoxScope.TakeoutTag(unit: Dp, camera: UnpackCamera, time: () -> Float) {
  Text(
    "takeout.zip",
    fontFamily = MonoFamily,
    fontWeight = FontWeight.Medium,
    fontSize = (unit.value * TAG_TEXT).sp,
    color = FolderInk,
    maxLines = 1,
    modifier =
      Modifier.align(Alignment.Center)
        .requiredSize(unit * TAG_W, unit * TAG_H)
        .graphicsLayer { placeAt(camera.project(Vec3(0f, BOX_H / 2f + boxHop(time()), BOX_D / 2f))) }
        .padding(top = unit * TAG_TOP),
  )
}

private fun kindColor(kind: TakeoutKind): FolderColor? =
  when (kind) {
    TakeoutKind.Subscriptions -> FolderColor.Sunflower
    TakeoutKind.PlaylistIndex -> FolderColor.Sky
    TakeoutKind.PlaylistVideos -> FolderColor.Periwinkle
    TakeoutKind.History -> FolderColor.Tangerine
    TakeoutKind.Other,
    TakeoutKind.Unreadable -> null
  }

@Composable
private fun BoxScope.FileCard(file: TakeoutFile, unit: Dp, camera: UnpackCamera, pose: () -> PieceAt) {
  val colors = plainTubeColors
  val fill = kindColor(file.kind)?.let(colors.folders::getValue) ?: Color.White
  Column(
    Modifier.align(Alignment.Center)
      .requiredSize(unit * FILE_W, unit * FILE_H)
      .graphicsLayer {
        val p = pose()
        placeAt(camera.project(p.at))
        scaleX *= p.scale
        scaleY *= p.scale
        rotationX = layerRotationX(p.turn.x)
        rotationZ = layerRotationZ(p.turn.z)
        alpha = if (p.out) 1f else 0f
      }
      .background(fill, RoundedCornerShape(unit * FILE_RADIUS))
      .padding(horizontal = unit * FILE_PAD_X, vertical = unit * FILE_PAD_Y),
  ) {
    Text(
      file.path.substringAfterLast('/'),
      fontFamily = MonoFamily,
      fontWeight = FontWeight.Medium,
      fontSize = (unit.value * FILE_NAME_TEXT).sp,
      color = FolderInk,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      rowsLabel(file),
      fontFamily = BodyFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = (unit.value * FILE_ROWS_TEXT).sp,
      color = FolderInk.copy(alpha = FILE_ROWS_ALPHA),
      maxLines = 1,
    )
  }
}

@Composable
private fun BoxScope.Coin(creator: TakeoutCreator, unit: Dp, camera: UnpackCamera, pose: () -> PieceAt) {
  val color = plainTubeColors.folders.getValue(coinColor(creator.id))
  Box(
    Modifier.align(Alignment.Center)
      .requiredSize(unit * COIN_SIZE)
      .graphicsLayer {
        val p = pose()
        val at = camera.project(p.at)
        placeAt(at)
        val near = camera.project(Vec3(p.at.x, p.at.y, p.at.z + COIN_SIZE / 2f))
        val far = camera.project(Vec3(p.at.x, p.at.y, p.at.z - COIN_SIZE / 2f))
        val lying = (near.y - far.y) / (COIN_SIZE * camera.unitPx * at.scale)
        scaleY *= lying * cos(p.turn.z)
        alpha = if (p.out) 1f else 0f
      }
      .background(color, CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      initials(creator.name),
      style = FolderTitleStyle.copy(fontSize = (unit.value * COIN_TEXT).sp, lineHeight = (unit.value * COIN_TEXT).sp),
      color = FolderInk,
    )
  }
}

/** What a recognised file held, in words. */
fun rowsLabel(file: TakeoutFile): String =
  when (file.kind) {
    TakeoutKind.Subscriptions -> plural(file.rows, "channel")
    TakeoutKind.PlaylistIndex -> plural(file.rows, "playlist")
    TakeoutKind.PlaylistVideos -> plural(file.rows, "video")
    TakeoutKind.History -> plural(file.rows, "entry", "entries")
    TakeoutKind.Other,
    TakeoutKind.Unreadable -> ""
  }
