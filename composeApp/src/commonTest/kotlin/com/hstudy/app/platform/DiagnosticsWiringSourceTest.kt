package com.hstudy.app.platform

import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertTrue

class DiagnosticsWiringSourceTest {
    @Test fun diagnosticsAreUsedByStabilityAndBackupFlows() {
        assertTrue(readSource("ui/child/ChildHomeScreen.kt").contains("startTrace(\"child_home\")"))
        assertTrue(readSource("ui/child/ChildTaskListScreen.kt").contains("startTrace(\"task_list\")"))
        val settings = readSource("ui/parent/ParentSettingsScreen.kt")
        assertTrue(settings.contains("recordNonFatal(\"backup\""))
        assertTrue(settings.contains("recordNonFatal(\"restore\""))
        assertTrue(settings.contains("recordNonFatal(\"sync\""))
    }

    private fun readSource(relative: String): String {
        val path = "src/commonMain/kotlin/com/hstudy/app/$relative"
        val candidates = listOf(path, "composeApp/$path", "../composeApp/$path")
        return candidates.firstNotNullOfOrNull { candidate ->
            runCatching { FileSystem.SYSTEM.read(candidate.toPath()) { readUtf8() } }.getOrNull()
        } ?: error("$relative not found")
    }
}
