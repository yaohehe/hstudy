package com.hstudy.app.ui.theme

import kotlin.test.Test
import kotlin.test.assertTrue

class TypographyOrderTest {
    @Test fun headlineScaleIsMonotonicallyDecreasing() {
        assertTrue(Typography.headlineLarge.fontSize >= Typography.headlineMedium.fontSize)
        assertTrue(Typography.headlineMedium.fontSize >= Typography.headlineSmall.fontSize)
        assertTrue(Typography.headlineSmall.fontSize >= Typography.titleLarge.fontSize)
    }
}
