package com.hstudy.app.ui.settings

import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsTransparencySourceTest {
    @Test fun settingsExposeVersionAndPrivacyWithoutStaleTranslationNote() {
        val source = readSource()
        assertFalse(source.contains("partialTranslationNote"))
        assertTrue(source.contains("platformAppVersion()"))
        assertTrue(source.contains("strings.privacySummaryTitle"))
        assertTrue(source.contains("showPrivacySummary"))
    }

    private fun readSource(): String {
        val relative = "src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt"
        val candidates = listOf(relative, "composeApp/$relative", "../composeApp/$relative")
        return candidates.firstNotNullOfOrNull { path ->
            runCatching { FileSystem.SYSTEM.read(path.toPath()) { readUtf8() } }.getOrNull()
        } ?: error("ParentSettingsScreen.kt not found")
    }
}
