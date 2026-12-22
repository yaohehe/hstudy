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
        assertTrue(source.split("minimumTouchTarget()").size - 1 >= 8)
        val parentTasks = readSource("ui/parent/ParentTaskManageScreen.kt")
        assertTrue(parentTasks.split("minimumTouchTarget()").size - 1 >= 5)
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
        val childHome = readSource("ui/child/ChildHomeScreen.kt")
        assertTrue(childHome.contains("contentDescription = title"))
        assertTrue(childHome.contains("contentDescription = entry.title"))
        val petState = readSource("ui/pet/PetState.kt")
        assertTrue(petState.contains("contentDescription = strings.previewTitle"))
        assertTrue(source.contains("strings.completedContentDescription"))
        assertTrue(stepper.contains("width(32.dp)"))
        assertTrue(source.contains("localizedPresetText(task.description, displayLanguage)"))
        assertFalse(Regex("""(?m)^\s*Text\(task\.description""").containsMatchIn(source))
        val approval = readSource("ui/parent/ParentApprovalScreen.kt")
        assertTrue(approval.split("minimumTouchTarget()").size - 1 >= 6)
        val rewardStore = readSource("ui/child/ChildRewardStoreScreen.kt")
        assertTrue(rewardStore.contains("contentDescription = localizedPresetText(reward.name"))
    }

    private fun readSource(relative: String): String {
        val path = "src/commonMain/kotlin/com/hstudy/app/$relative"
        val candidates = listOf(path, "composeApp/$path", "../composeApp/$path")
        return candidates.firstNotNullOfOrNull { candidate ->
            runCatching { FileSystem.SYSTEM.read(candidate.toPath()) { readUtf8() } }.getOrNull()
        } ?: error("$relative not found")
    }
}
