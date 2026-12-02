package com.hstudy.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.hstudy.app.platform.platformReduceMotionEnabled

val LocalReduceMotion = staticCompositionLocalOf { false }

internal fun ambientAnimationProgress(reduceMotion: Boolean, elapsedFraction: Float): Float =
    if (reduceMotion) 0f else elapsedFraction

internal fun breathingDisplayScale(reduceMotion: Boolean, animatedScale: Float): Float =
    if (reduceMotion) 1f else animatedScale

@Composable
fun rememberReduceMotionEnabled(): Boolean = platformReduceMotionEnabled()
