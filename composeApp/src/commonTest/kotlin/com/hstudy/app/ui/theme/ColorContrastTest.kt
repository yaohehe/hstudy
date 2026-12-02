package com.hstudy.app.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

class ColorContrastTest {
    @Test fun warningEmphasisMeetsAaOnLightContainers() {
        assertTrue(contrast(M3WarningEmphasis, M3SurfaceContainerHigh) >= 4.5)
        assertTrue(contrast(M3WarningEmphasis, M3SurfaceContainerHighest) >= 4.5)
    }

    @Test fun darkWarningEmphasisMeetsAaOnDarkContainers() {
        assertTrue(contrast(M3DarkWarningEmphasis, M3DarkSurfaceContainerHigh) >= 4.5)
        assertTrue(contrast(M3DarkWarningEmphasis, M3DarkSurfaceContainerHighest) >= 4.5)
    }

    @Test fun reviewedGoldSampleIsReproduced() {
        assertTrue(contrast(Color(0xFFCF9B34), Color(0xFFECE6E3)) < 4.5)
    }

    private fun contrast(first: Color, second: Color): Double {
        val firstLuminance = luminance(first)
        val secondLuminance = luminance(second)
        return (max(firstLuminance, secondLuminance) + 0.05) /
            (min(firstLuminance, secondLuminance) + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun linearize(channel: Float): Double =
            if (channel <= 0.04045f) channel / 12.92
            else ((channel + 0.055) / 1.055).toDouble().pow(2.4)

        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }
}
