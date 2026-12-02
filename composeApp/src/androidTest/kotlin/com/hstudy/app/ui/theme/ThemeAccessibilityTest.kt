package com.hstudy.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.hstudy.app.ui.common.bouncyClickable
import org.junit.Rule
import org.junit.Test

class ThemeAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun compactCustomClickTargetExpandsToMinimumTouchSize() {
        compose.setContent {
            Box(
                modifier = Modifier
                    .testTag("compact-action")
                    .bouncyClickable(onClick = {})
                    .size(13.dp)
            )
        }

        compose.onNodeWithTag("compact-action")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }
}
