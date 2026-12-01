package com.daniakash.plaintube.ui.motion

import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween

private const val COVER_POP_DELAY_MS = 300

fun <T> dockIn(): TweenSpec<T> = tween(durationMillis = 450, easing = BackOut14)

fun <T> queueStep(): TweenSpec<T> = tween(durationMillis = 420, easing = Power3Out)

fun <T> folderOpen(): TweenSpec<T> = tween(durationMillis = 900, delayMillis = 100, easing = BackOut16)

fun <T> flyerAdd(): TweenSpec<T> = tween(durationMillis = 500, easing = Power2In)

fun <T> flyerRemove(): TweenSpec<T> = tween(durationMillis = 500, easing = Power2Out)

fun <T> coverPop(adding: Boolean): TweenSpec<T> =
  tween(durationMillis = 550, delayMillis = if (adding) COVER_POP_DELAY_MS else 0, easing = BackOut24)

fun <T> sortFly(): TweenSpec<T> = tween(durationMillis = 420, easing = Power2In)

fun <T> sortSettle(): TweenSpec<T> = tween(durationMillis = 300, easing = Power2Out)

fun <T> sortSkip(): TweenSpec<T> = tween(durationMillis = 300, easing = Power2In)

/** Played forward, then back. */
fun <T> flapNod(): TweenSpec<T> = tween(durationMillis = 180)
