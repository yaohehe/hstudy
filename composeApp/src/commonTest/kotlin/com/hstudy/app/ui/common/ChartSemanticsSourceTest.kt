package com.hstudy.app.ui.common

import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertTrue

class ChartSemanticsSourceTest {
    @Test fun productionChartsExposeSemantics() {
        assertTrue(readSource("ui/common/PomodoroTimer.kt").contains(".chartProgressSemantics("))
        assertTrue(readSource("ui/common/LearningTree.kt").contains(".chartSemantics("))
        assertTrue(readSource("ui/parent/ParentDashboardScreen.kt").contains(".chartSemantics("))
    }

    @Test fun recurringMotionIsGuardedByReduceMotion() {
        assertTrue(readSource("ui/role/RoleSelectScreen.kt").contains("if (reduceMotion)"))
        assertTrue(readSource("ui/common/VisualEffects.kt").contains("if (reduceMotion)"))
        assertTrue(readSource("ui/common/Animations.kt").contains("LocalReduceMotion.current"))
    }

    private fun readSource(relative: String): String {
        val path = "src/commonMain/kotlin/com/hstudy/app/$relative"
        val candidates = listOf(path, "composeApp/$path", "../composeApp/$path")
        return candidates.firstNotNullOfOrNull { candidate ->
            runCatching { FileSystem.SYSTEM.read(candidate.toPath()) { readUtf8() } }.getOrNull()
        } ?: error("$relative not found")
    }
}
