package com.hstudy.app.ui.theme

import kotlin.test.Test
import kotlin.test.assertEquals

class ReduceMotionTest {
    @Test fun ambientAnimationStopsWhenReduceMotionIsEnabled() {
        assertEquals(0f, ambientAnimationProgress(reduceMotion = true, elapsedFraction = 0.75f))
    }

    @Test fun ambientAnimationRunsOtherwise() {
        assertEquals(0.75f, ambientAnimationProgress(reduceMotion = false, elapsedFraction = 0.75f))
    }

    @Test fun breathingScaleStaysStaticWhenReduceMotionIsEnabled() {
        assertEquals(1f, breathingDisplayScale(reduceMotion = true, animatedScale = 0.55f))
    }

    @Test fun breathingScaleAnimatesOtherwise() {
        assertEquals(0.55f, breathingDisplayScale(reduceMotion = false, animatedScale = 0.55f))
    }
}
