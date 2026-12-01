package com.daniakash.plaintube.components.scenes

import androidx.compose.animation.core.Easing
import androidx.compose.ui.util.lerp
import com.daniakash.plaintube.ui.motion.BounceOut
import com.daniakash.plaintube.ui.motion.Power2Out
import com.daniakash.plaintube.ui.motion.SineInOut
import com.daniakash.plaintube.ui.motion.backOut
import com.daniakash.plaintube.ui.motion.seg
import kotlin.math.PI
import kotlin.math.floor

/** The most files the unpacking shows rising out of the box. */
const val UNPACK_FILES = 7

/** The most creator coins the unpacking tips out. */
const val UNPACK_COINS = 28

private const val HOP_AT = 0.15f
private const val HOP_LEG = 0.09f
private const val HOP_LEGS = 4
private const val HOP_HEIGHT = 0.05f
private const val LID_AT = 0.5f
private const val LID_SECONDS = 0.6f
private const val LID_OPEN = -2.62f
private const val FILES_AT = 0.95f
private const val FILE_STEP = 0.26f
private const val RISE_SECONDS = 0.22f
private const val LAND_SECONDS = 0.36f
private const val TURN_SECONDS = 0.5f
private const val GROW_SECONDS = 0.4f
private const val GROW_FROM = 0.8f
private const val COINS_AFTER = 0.25f
private const val COIN_STEP = 0.045f
private const val COIN_SECONDS = 0.55f
private const val COIN_UP_SECONDS = 0.26f
private const val COIN_DOWN_SECONDS = 0.29f
private const val COIN_PEAK = 1.25f
private const val COIN_REST = 0.03f
private const val COIN_SPIN = 4f * PI.toFloat()
private const val COINS_ACROSS = 6
private const val COIN_GAP = 0.38f
private const val COIN_STAGGER = 0.1f
private const val COIN_ROW_DEPTH = 0.36f
private const val COIN_FRONT = 1f
private const val START_Y = 0.3f
private const val RISE_Y = 1.05f
private const val RISE_Z = 0.15f
private const val STACK_Y = 1.02f
private const val STACK_STEP = 0.35f
private const val STACK_Z = -0.2f
private const val STACK_Z_STEP = 0.05f
private const val FILE_TIP = -0.1f
private const val FILE_FAN = 0.012f
private val BackOut14 = backOut(1.4f)
private val BackOut15 = backOut(1.5f)
private val PowerOneOut = Easing { t -> 1f - (1f - t) * (1f - t) }

/** When file [index] appears and starts to rise, in seconds. */
fun fileStart(index: Int): Float = FILES_AT + index * FILE_STEP

/** When coin [index] leaves the box, after [files] files have risen, in seconds. */
fun coinStart(files: Int, index: Int): Float = FILES_AT + files * FILE_STEP + COINS_AFTER + index * COIN_STEP

/** The whole unpacking's length for [files] files and [coins] coins, in seconds. */
fun unpackLength(files: Int, coins: Int): Float = coinStart(files, (coins - 1).coerceAtLeast(0)) + COIN_SECONDS

/** How many of [files] files have come out by [t]. */
fun filesOutAt(t: Float, files: Int): Int = (0 until files).count { fileStart(it) <= t }

/** The box's hop at [t]: four quick legs up and down, in world units. */
fun boxHop(t: Float): Float {
  val legs = (t - HOP_AT) / HOP_LEG
  if (legs <= 0f || legs >= HOP_LEGS) return 0f
  val leg = floor(legs).toInt()
  val k = SineInOut.transform(legs - leg)
  return HOP_HEIGHT * if (leg % 2 == 0) k else 1f - k
}

/** The lid's turn about its back hinge at [t], radians: 0 closed, about -150 degrees open. */
fun lidTurn(t: Float): Float = LID_OPEN * seg(t, LID_AT, LID_SECONDS, BackOut15)

/** A file card or coin in the unpacking: where it is, its turns (radians), scale, and whether it is out yet. */
data class PieceAt(val at: Vec3, val turn: Vec3, val scale: Float, val out: Boolean)

/** File [index] of [count] at [t]: rises out of the box, then lands in a stack above it, tipped and fanned. */
fun fileAt(t: Float, index: Int, count: Int): PieceAt {
  val start = fileStart(index)
  val rise = seg(t, start, RISE_SECONDS, Power2Out)
  val land = seg(t, start + RISE_SECONDS, LAND_SECONDS, BackOut14)
  val stackY = STACK_Y + (count - 1 - index) * STACK_STEP
  val stackZ = STACK_Z + index * STACK_Z_STEP
  val turn = seg(t, start, TURN_SECONDS, Power2Out)
  val fan = (index - (count - 1) / 2f) * FILE_FAN
  return PieceAt(
    at = Vec3(0f, lerp(lerp(START_Y, RISE_Y, rise), stackY, land), lerp(lerp(0f, RISE_Z, rise), stackZ, land)),
    turn = Vec3(FILE_TIP * turn, 0f, fan * turn),
    scale = lerp(GROW_FROM, 1f, seg(t, start, GROW_SECONDS, PowerOneOut)),
    out = t >= start,
  )
}

/** Coin [index] at [t] after [files] files: hops out of the box, spinning, and bounces into rows of six in front. */
fun coinAt(t: Float, index: Int, files: Int): PieceAt {
  val start = coinStart(files, index)
  val row = index / COINS_ACROSS
  val column = index % COINS_ACROSS
  val x = (column - (COINS_ACROSS - 1) / 2f) * COIN_GAP + if (row % 2 == 1) COIN_STAGGER else 0f
  val z = COIN_FRONT + row * COIN_ROW_DEPTH
  val travel = seg(t, start, COIN_SECONDS)
  val up = seg(t, start, COIN_UP_SECONDS, Power2Out)
  val down = seg(t, start + COIN_UP_SECONDS, COIN_DOWN_SECONDS, BounceOut)
  return PieceAt(
    at = Vec3(lerp(0f, x, travel), lerp(lerp(START_Y, COIN_PEAK, up), COIN_REST, down), lerp(0f, z, travel)),
    turn = Vec3(0f, 0f, COIN_SPIN * travel),
    scale = 1f,
    out = t >= start,
  )
}
