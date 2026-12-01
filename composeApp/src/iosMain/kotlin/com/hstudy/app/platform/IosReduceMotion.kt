package com.hstudy.app.platform

import androidx.compose.runtime.Composable
import platform.UIKit.UIAccessibility

@Composable
internal actual fun platformReduceMotionEnabled(): Boolean =
    UIAccessibility.isReduceMotionEnabled
