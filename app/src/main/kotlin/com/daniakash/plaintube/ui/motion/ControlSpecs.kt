package com.daniakash.plaintube.ui.motion

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

fun <T> press(): TweenSpec<T> = tween(durationMillis = 150, easing = EaseStandard)

fun <T> switchThumb(): TweenSpec<T> = tween(durationMillis = 220, easing = EaseStandard)

fun <T> switchTrack(): TweenSpec<T> = tween(durationMillis = 200)

fun <T> tabPill(): TweenSpec<T> = tween(durationMillis = 250, easing = EaseStandard)

fun <T> folderHover(): TweenSpec<T> = tween(durationMillis = 350, easing = EaseStandard)

fun <T> progressFill(): TweenSpec<T> = tween(durationMillis = 350, easing = EaseStandard)

fun <T> tiltIn(): TweenSpec<T> = tween(durationMillis = 350, easing = Power2Out)

fun <T> tiltOut(): TweenSpec<T> = tween(durationMillis = 500, easing = Power3Out)

/** Close to the prototype's 9 per second lerp. */
fun <T> carouselSettle(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = Spring.StiffnessLow)
