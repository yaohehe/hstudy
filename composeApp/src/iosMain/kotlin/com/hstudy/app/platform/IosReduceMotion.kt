package com.hstudy.app.platform

import androidx.compose.runtime.Composable
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

@Composable
internal actual fun platformReduceMotionEnabled(): Boolean =
    UIAccessibilityIsReduceMotionEnabled()
