package com.daniakash.plaintube.ui.motion

import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween

private const val REVEAL_MAX_DELAY_MS = 200

/** Old page leaves. */
fun <T> routeOut(): TweenSpec<T> = tween(durationMillis = 360, easing = Power2In)

/** New page arrives. */
fun <T> routeIn(): TweenSpec<T> = tween(durationMillis = 420, delayMillis = 100, easing = Power3Out)

/** Scroll reveal for list items. */
fun <T> reveal(delayMs: Int): TweenSpec<T> =
  tween(durationMillis = 550, delayMillis = delayMs.coerceAtMost(REVEAL_MAX_DELAY_MS), easing = Power3Out)

fun <T> sheetIn(): TweenSpec<T> = tween(durationMillis = 420, easing = Power3Out)

fun <T> sheetOut(): TweenSpec<T> = tween(durationMillis = 220, easing = Power2In)

fun <T> scrimFade(): TweenSpec<T> = tween(durationMillis = 250)

fun <T> toastIn(): TweenSpec<T> = tween(durationMillis = 320, easing = BackOut18)

const val TOAST_HOLD_MS = 3200L

/** A snackbar that offers something to do about the queue stays longer. */
const val OFFER_HOLD_MS = 7000L

fun <T> watchIn(): TweenSpec<T> = tween(durationMillis = 460, easing = Power3Out)

fun <T> watchExpand(): TweenSpec<T> = tween(durationMillis = 420, easing = Power3Out)

fun <T> watchOut(): TweenSpec<T> = tween(durationMillis = 340, easing = Power2In)
