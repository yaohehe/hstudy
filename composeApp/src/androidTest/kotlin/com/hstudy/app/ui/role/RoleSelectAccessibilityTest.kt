package com.hstudy.app.ui.role

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.hstudy.app.i18n.AppStringsZh
import com.hstudy.app.i18n.LocalDisplayLanguage
import com.hstudy.app.i18n.LocalStrings
import com.hstudy.app.i18n.DisplayLanguage
import com.hstudy.app.ui.theme.HStudyTheme
import com.hstudy.app.ui.theme.LocalReduceMotion
import com.hstudy.app.ui.theme.WindowSizeClass
import org.junit.Rule
import org.junit.Test

class RoleSelectAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun reducedMotionKeepsRoleActionsVisibleAndTouchSized() {
        val strings = AppStringsZh.role
        compose.mainClock.autoAdvance = false
        compose.setContent {
            HStudyTheme {
                CompositionLocalProvider(
                    LocalStrings provides AppStringsZh,
                    LocalDisplayLanguage provides DisplayLanguage.ZH,
                    LocalReduceMotion provides true,
                ) {
                    RoleSelectScreen(
                        onParentSelected = {},
                        onChildSelected = {},
                        windowSizeClass = WindowSizeClass(),
                    )
                }
            }
        }
        compose.mainClock.advanceTimeBy(30_000)
        compose.mainClock.autoAdvance = true

        compose.onNodeWithText(strings.parentEntry)
            .assertExists()
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText(strings.childEntry)
            .assertExists()
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
    }
}
