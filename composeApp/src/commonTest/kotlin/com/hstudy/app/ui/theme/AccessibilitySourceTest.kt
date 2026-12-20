package com.hstudy.app.ui.theme

import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccessibilitySourceTest {
    @Test fun decorativeStarIsNotExposedAsText() {
        val source = readSource("ui/role/RoleSelectScreen.kt")
        assertFalse(Regex("""Text\s*\(\s*"⭐"""").containsMatchIn(source))
        assertTrue(source.contains("Canvas("))
        assertTrue(source.contains("clearAndSetSemantics"))
    }

    @Test fun compactFilterChipsHaveMinimumTouchTargets() {
        val source = readSource("ui/child/ChildTaskListScreen.kt")
        assertTrue(source.split("minimumTouchTarget()").size - 1 >= 4)
        val parentTasks = readSource("ui/parent/ParentTaskManageScreen.kt")
        assertTrue(parentTasks.split("minimumTouchTarget()").size - 1 >= 4)
        val schedule = readSource("ui/schedule/ParentScheduleManageScreen.kt")
        assertTrue(schedule.contains("minimumTouchTarget()"))
        val stepper = readSource("ui/common/CommonComponents.kt")
        assertTrue(stepper.split("minimumTouchTarget()").size - 1 >= 2)
        val rewardManage = readSource("ui/parent/ParentRewardManageScreen.kt")
        assertTrue(rewardManage.contains("minimumTouchTarget()"))
        assertFalse(rewardManage.contains("Modifier.height(24.dp)"))
        val parentHome = readSource("ui/parent/ParentHomeScreen.kt")
        assertTrue(parentHome.contains("contentDescription = spec.title"))
        assertTrue(parentHome.contains("strings.syncOverdueTitle(syncDaysAgo)"))
        val assignTask = readSource("ui/parent/ParentAssignTaskScreen.kt")
        assertTrue(assignTask.split("contentDescription = strings.").size - 1 >= 4)
        assertTrue(source.contains("notCheckedInContentDescription"))
        val rewardEdit = readSource("ui/parent/ParentRewardEditScreen.kt")
        assertTrue(rewardEdit.contains("contentDescription = optionLabel"))
    }

    private fun readSource(relative: String): String {
        val path = "src/commonMain/kotlin/com/hstudy/app/$relative"
        val candidates = listOf(path, "composeApp/$path", "../composeApp/$path")
        return candidates.firstNotNullOfOrNull { candidate ->
            runCatching { FileSystem.SYSTEM.read(candidate.toPath()) { readUtf8() } }.getOrNull()
        } ?: error("$relative not found")
    }
}
