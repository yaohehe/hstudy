package com.hstudy.app.ui.theme

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.hstudy.app.i18n.AppStringsZh
import com.hstudy.app.i18n.DisplayLanguage
import com.hstudy.app.i18n.LocalDisplayLanguage
import com.hstudy.app.i18n.LocalStrings
import com.hstudy.app.ui.role.RoleSelectScreen
import com.hstudy.app.ui.theme.LocalReduceMotion
import com.hstudy.app.ui.theme.WindowSizeClass
import org.junit.Rule
import org.junit.Test

class RuntimeConfigurationAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun darkThemeKeepsRoleActionsVisibleAndTouchSized() {
        renderRoleSelect(darkTheme = true, fontScale = 1f)
        assertRoleActions()
    }

    @Test
    fun largeFontScaleKeepsRoleActionsVisibleAndTouchSized() {
        renderRoleSelect(darkTheme = false, fontScale = 1.5f)
        assertRoleActions()
    }

    private fun renderRoleSelect(darkTheme: Boolean, fontScale: Float) {
        val strings = AppStringsZh.role
        compose.setContent {
            HStudyTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalStrings provides AppStringsZh,
                    LocalDisplayLanguage provides DisplayLanguage.ZH,
                    LocalReduceMotion provides true,
                    LocalDensity provides Density(density = 1f, fontScale = fontScale),
                ) {
                    RoleSelectScreen(
                        onParentSelected = {},
                        onChildSelected = {},
                        windowSizeClass = WindowSizeClass(),
                    )
                }
            }
        }

        compose.onNodeWithText(strings.parentEntry).assertExists()
        compose.onNodeWithText(strings.childEntry).assertExists()
    }

    private fun assertRoleActions() {
        val strings = AppStringsZh.role
        compose.onNodeWithText(strings.parentEntry)
            .assertIsDisplayed()
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText(strings.childEntry)
            .assertIsDisplayed()
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }
}
