package com.hstudy.app.ui.navigation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hstudy.app.AppGraph
import com.hstudy.app.MainActivity
import com.hstudy.app.data.local.entity.TaskCategory
import com.hstudy.app.data.local.entity.TaskEntity
import com.hstudy.app.data.preferences.UserPreferences
import com.hstudy.app.i18n.AppLanguage
import com.hstudy.app.i18n.AppStringsZh
import com.hstudy.app.i18n.ParentGateStringsZh
import com.hstudy.app.i18n.RoleStringsZh
import com.hstudy.app.i18n.SettingsStringsZh
import com.hstudy.app.i18n.TaskListStringsZh
import com.hstudy.app.i18n.appLanguageFromStorage
import com.hstudy.app.platform.NotificationRoutes
import com.hstudy.app.platform.Platform
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidBackAndDeepLinkTest {
    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain
        .outerRule(AuthorizationFixtureRule())
        .around(NotificationPermissionRule())
        .around(composeRule)

    private var previousLanguage: String? = null
    private var previousRole: String? = null
    private var previousPassword: UserPreferences.ParentPasswordRawSnapshot? = null
    private var createdTaskId: Long? = null

    @After
    fun cleanUpTaskAndActivity() = runBlocking {
        Platform.consumePendingRoute()
        createdTaskId?.let { AppGraph.taskRepository.deleteTask(it) }
        createdTaskId = null
        runCatching { composeRule.waitForIdle() }
        val activity = runCatching { composeRule.activity }.getOrNull()
        if (activity != null && !activity.isDestroyed) {
            if (!activity.isFinishing) composeRule.runOnIdle { activity.finish() }
            // Destroy can lag on a slow CPU; ActivityScenarioRule.after waits for it too.
            runCatching { composeRule.waitUntil(timeoutMillis = 15_000) { activity.isDestroyed } }
        }
    }

    private inner class AuthorizationFixtureRule : TestRule {
        override fun apply(base: Statement, description: Description): Statement = object : Statement() {
            override fun evaluate() {
                runBlocking {
                    AppGraph.init()
                    Platform.consumePendingRoute()
                    previousLanguage = AppGraph.userPreferences.appLanguage.first()
                    previousRole = AppGraph.userPreferences.currentRole.first()
                    previousPassword = AppGraph.userPreferences.snapshotParentPasswordRawForTest()
                    AppGraph.userPreferences.setAppLanguage(AppLanguage.ZH)
                    AppGraph.userPreferences.setParentPassword("task13-parent-password")
                    AppGraph.userPreferences.clearRole()
                }
                try {
                    base.evaluate()
                } finally {
                    runBlocking {
                        previousLanguage?.let { AppGraph.userPreferences.setAppLanguage(appLanguageFromStorage(it)) }
                        if (previousRole == null) {
                            AppGraph.userPreferences.clearRole()
                        } else {
                            AppGraph.userPreferences.setRole(previousRole!!)
                        }
                        val passwordSnapshot = previousPassword
                        if (passwordSnapshot == null) {
                            AppGraph.userPreferences.clearParentPassword()
                        } else {
                            AppGraph.userPreferences.restoreParentPasswordRawForTest(passwordSnapshot)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun backAtDepthThreePopsToTaskListThenHome() {
        runBlocking {
            createdTaskId = AppGraph.taskRepository.addTask(
                TaskEntity(title = "Task 13 back navigation", category = TaskCategory.BASIC, points = 1)
            )
        }
        awaitRoleSelection()
        composeRule.onNodeWithText(RoleStringsZh.childEntry).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(AppStringsZh.childHome.ctaTodayMustDoTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(AppStringsZh.childHome.ctaTodayMustDoTitle).performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(TaskListStringsZh.checkInTitle).fetchSemanticsNodes().isNotEmpty()
        }
        val taskTitle = "Task 13 back navigation"
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(taskTitle))
            }.isSuccess
        }
        composeRule.onNodeWithText(taskTitle).assertIsDisplayed()
        composeRule.onAllNodesWithText("📝")[0].performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(TaskListStringsZh.proofButton).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(TaskListStringsZh.proofButton).performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(AppStringsZh.childProofCapture.title).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(TaskListStringsZh.checkInTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(TaskListStringsZh.checkInTitle).assertIsDisplayed()

        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(AppStringsZh.childHome.ctaTodayMustDoTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(AppStringsZh.childHome.ctaTodayMustDoTitle).assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
    }

    @Test
    fun activityRecreationKeepsCurrentRouteAndBackStack() {
        runBlocking {
            createdTaskId = AppGraph.taskRepository.addTask(
                TaskEntity(title = "Task 13 recreate navigation", category = TaskCategory.BASIC, points = 1)
            )
        }
        awaitRoleSelection()
        composeRule.onNodeWithText(RoleStringsZh.childEntry).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(AppStringsZh.childHome.ctaTodayMustDoTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(AppStringsZh.childHome.ctaTodayMustDoTitle).performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(TaskListStringsZh.checkInTitle).fetchSemanticsNodes().isNotEmpty()
        }
        val taskTitle = "Task 13 recreate navigation"
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(taskTitle))
            }.isSuccess
        }
        composeRule.onAllNodesWithText("📝")[0].performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(TaskListStringsZh.proofButton).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(TaskListStringsZh.proofButton).performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(AppStringsZh.childProofCapture.title).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(AppStringsZh.childProofCapture.title).assertIsDisplayed()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(TaskListStringsZh.checkInTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(AppStringsZh.childHome.ctaTodayMustDoTitle).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun rootBackFinishesNormally() {
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            val activity = runCatching { composeRule.activity }.getOrNull()
            activity == null || activity.isFinishing
        }
    }

    @Test
    fun coldMainActivityIntentStoresRouteBeforeAuthorization() {
        composeRule.activityRule.scenario.close()
        val intent = Intent(
            InstrumentationRegistry.getInstrumentation().targetContext,
            MainActivity::class.java,
        ).apply {
            putExtra(NotificationRoutes.EXTRA_ROUTE, NotificationRoutes.WEEKLY_REPORT)
        }
        val scenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            scenario.onActivity { activity ->
                assertEquals(NotificationRoutes.WEEKLY_REPORT, Platform.pendingRoute)
                assertFalse(activity.isFinishing)
            }
        } finally {
            scenario.close()
            Platform.consumePendingRoute()
        }
    }

    @Test
    fun coldActivityRecreationDeepLinkWaitsForPasswordThenNavigatesAndConsumesRoute() {
        composeRule.runOnIdle {
            composeRule.activity.intent.putExtra(NotificationRoutes.EXTRA_ROUTE, NotificationRoutes.WEEKLY_REPORT)
        }
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(NotificationRoutes.WEEKLY_REPORT, Platform.pendingRoute) }

        awaitRoleSelection()
        composeRule.onNodeWithText(RoleStringsZh.parentEntry).performClick()
        awaitGateNode(ParentGateStringsZh.passwordGateTitle, "cold-recreation parent gate opens")
        composeRule.runOnIdle { assertEquals(NotificationRoutes.WEEKLY_REPORT, Platform.pendingRoute) }
        val passwordField = composeRule.onNode(hasSetTextAction())
        passwordField.performTextReplacement("task13-parent-password")
        composeRule.onNodeWithText(SettingsStringsZh.passwordOkButton).performClick()
        awaitGateNode(ParentGateStringsZh.passwordGateTitle, "cold-recreation parent authorization", absent = true)
        awaitRouteConsumed("cold-recreation parent authorization")
        awaitWeeklyReport("cold-recreation parent authorization")

        composeRule.onNodeWithText(AppStringsZh.weeklyTracker.titleParent).assertIsDisplayed()
        composeRule.runOnIdle { assertNull(Platform.pendingRoute) }
    }

    @Test
    fun warmMainActivityIntentUpdatesRouteBeforeAuthorization() {
        awaitRoleSelection()
        val intent = Intent(composeRule.activity, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(NotificationRoutes.EXTRA_ROUTE, NotificationRoutes.SCHEDULE)
        }

        deliverWarmIntent(intent)
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertEquals(NotificationRoutes.SCHEDULE, Platform.pendingRoute) }
    }

    @Test
    fun parentDeepLinkWaitsForPasswordThenNavigatesAndConsumesRoute() {
        awaitRoleSelection()
        val intent = Intent(composeRule.activity, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(NotificationRoutes.EXTRA_ROUTE, NotificationRoutes.WEEKLY_REPORT)
        }
        deliverWarmIntent(intent)
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(NotificationRoutes.WEEKLY_REPORT, Platform.pendingRoute) }
        awaitRoleSelection()
        composeRule.onNodeWithText(RoleStringsZh.parentEntry).performClick()
        awaitGateNode(ParentGateStringsZh.passwordGateTitle, "warm parent gate opens")
        composeRule.onNode(hasSetTextAction()).performTextInput("wrong-password")
        composeRule.onNodeWithText(SettingsStringsZh.passwordOkButton).performClick()
        awaitGateNode(ParentGateStringsZh.passwordGateWrongPasswordError, "warm wrong password rejected")
        composeRule.runOnIdle { assertEquals(NotificationRoutes.WEEKLY_REPORT, Platform.pendingRoute) }

        val passwordField = composeRule.onNode(hasSetTextAction())
        passwordField.performTextReplacement("task13-parent-password")
        composeRule.onNodeWithText(SettingsStringsZh.passwordOkButton).performClick()
        awaitGateNode(ParentGateStringsZh.passwordGateTitle, "warm parent authorization", absent = true)
        awaitRouteConsumed("warm parent authorization")
        awaitWeeklyReport("warm parent authorization")

        composeRule.onNodeWithText(AppStringsZh.weeklyTracker.titleParent).assertIsDisplayed()
        composeRule.runOnIdle { assertNull(Platform.pendingRoute) }
    }

    @Test
    fun multipleNotificationClicksBeforeAuthorizationUseTheLatestRoute() {
        awaitRoleSelection()
        val firstIntent = Intent(composeRule.activity, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(NotificationRoutes.EXTRA_ROUTE, NotificationRoutes.SCHEDULE)
        }
        deliverWarmIntent(firstIntent)
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(NotificationRoutes.SCHEDULE, Platform.pendingRoute) }

        val latestIntent = Intent(composeRule.activity, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(NotificationRoutes.EXTRA_ROUTE, NotificationRoutes.WEEKLY_REPORT)
        }
        deliverWarmIntent(latestIntent)
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals(NotificationRoutes.WEEKLY_REPORT, Platform.pendingRoute) }

        awaitRoleSelection()
        composeRule.onNodeWithText(RoleStringsZh.parentEntry).performClick()
        awaitGateNode(ParentGateStringsZh.passwordGateTitle, "two warm offers parent gate opens")
        composeRule.onNode(hasSetTextAction()).performTextInput("task13-parent-password")
        composeRule.onNodeWithText(SettingsStringsZh.passwordOkButton).performClick()
        awaitGateNode(ParentGateStringsZh.passwordGateTitle, "two warm offers parent authorization", absent = true)
        awaitRouteConsumed("two warm offers after parent authorization")
        awaitWeeklyReport("two warm offers after parent authorization")

        composeRule.onNodeWithText(AppStringsZh.weeklyTracker.titleParent).assertIsDisplayed()
        composeRule.runOnIdle { assertNull(Platform.pendingRoute) }
    }

    private fun awaitRoleSelection() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            hasNode(RoleStringsZh.childEntry) && hasNode(RoleStringsZh.parentEntry)
        }
    }

    private fun hasNode(text: String): Boolean =
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    /** Screen identity plus the pending offer: enough to tell which stage of the hand-off stopped. */
    private fun deepLinkSnapshot(): String = runCatching {
        buildString {
            append("pendingRoute=").append(Platform.pendingRoute)
            append(", roleSelect=").append(hasNode(RoleStringsZh.childEntry))
            append(", passwordGate=").append(hasNode(ParentGateStringsZh.passwordGateTitle))
            append(", wrongPasswordError=").append(hasNode(ParentGateStringsZh.passwordGateWrongPasswordError))
            append(", childHome=").append(hasNode(AppStringsZh.childHome.ctaTodayMustDoTitle))
            append(", weeklyReport=").append(hasNode(AppStringsZh.weeklyTracker.titleParent))
        }
    }.getOrElse { "pendingRoute=${Platform.pendingRoute}, semantics unreadable ($it)" }

    /**
     * Polls [probe] and reports **why** it stopped: reached, timed out, or the probe itself threw.
     *
     * The previous shape was `runCatching { waitUntil(...) }.isSuccess` followed by a single
     * "never happened" message, which collapsed all three outcomes together. That hid the cause in
     * the field: on 2026-12-13 the API 31 job failed 5.7 s after the test started against a 30 s
     * bound, so `waitUntil` had thrown (probe-side, e.g. `fetchSemanticsNodes()` with no attached
     * Compose root) rather than timed out — and the throwable was discarded before the message was
     * built. Fixed short waits are not the only way to get a false navigation failure; swallowing
     * the probe's exception is another.
     *
     * The parent gate also hashes the password with 600k PBKDF2 iterations inside the DataStore
     * actor, so on a slow CPU the dialog can legitimately stay open for seconds after OK is
     * pressed; that is why these bounds are generous instead of fixed short sleeps.
     */
    private fun awaitStage(stage: String, expectation: String, timeoutMillis: Long, probe: () -> Boolean) {
        val started = SystemClock.elapsedRealtime()
        var thrown: Throwable? = null
        try {
            composeRule.waitUntil(timeoutMillis = timeoutMillis, condition = probe)
            return
        } catch (error: Throwable) {
            thrown = error
        }
        val elapsed = SystemClock.elapsedRealtime() - started
        val kind = if (elapsed >= timeoutMillis) "timed out" else "probe threw"
        val error = thrown
        val cause = if (error == null) {
            "no throwable captured"
        } else {
            "${error.javaClass.name}: ${error.message} :: " +
                error.stackTraceToString().lineSequence().filter { it.startsWith("at ") }
                    .take(5).joinToString(" <- ")
        }
        fail("[$stage] $expectation — $kind after ${elapsed}ms of ${timeoutMillis}ms; cause: $cause; state: ${deepLinkSnapshot()}")
    }

    private fun awaitGateNode(text: String, stage: String, absent: Boolean = false) {
        awaitStage(
            stage = stage,
            expectation = "\"$text\" should have ${if (absent) "disappeared" else "appeared"}",
            timeoutMillis = 30_000,
            probe = { hasNode(text) != absent },
        )
    }

    private fun awaitRouteConsumed(stage: String) {
        awaitStage(
            stage = stage,
            expectation = "pendingRoute should have been consumed",
            timeoutMillis = 10_000,
            probe = { Platform.pendingRoute == null },
        )
    }

    private fun awaitWeeklyReport(stage: String) {
        awaitStage(
            stage = stage,
            expectation = "parent_weekly_report should have been rendered",
            timeoutMillis = 30_000,
            probe = { hasNode(AppStringsZh.weeklyTracker.titleParent) },
        )
    }

    /**
     * `MutableStateFlow.value=` resumes a `Dispatchers.Main.immediate` collector synchronously, so the
     * App hand-off already runs while `onNewIntent` is still on the stack. The offer is therefore only
     * retained when the current route has no role; a role-matched route consumes it inside this call.
     */
    private fun deliverWarmIntent(intent: Intent, retained: Boolean = true) {
        val expectedRoute = checkNotNull(intent.getStringExtra(NotificationRoutes.EXTRA_ROUTE))
        composeRule.runOnIdle {
            val activity = composeRule.activity
            val scenarioIntent = activity.intent
            MainActivity::class.java.getDeclaredMethod("onNewIntent", Intent::class.java)
                .apply { isAccessible = true }
                .invoke(activity, intent)
            assertEquals(if (retained) expectedRoute else null, Platform.pendingRoute)
            activity.setIntent(scenarioIntent)
        }
    }

    @Test
    fun parentDeepLinkIsConsumedWithoutNavigationWhenChildRoleIsActive() {
        awaitRoleSelection()
        composeRule.onNodeWithText(RoleStringsZh.childEntry).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(AppStringsZh.childHome.ctaTodayMustDoTitle).fetchSemanticsNodes().isNotEmpty()
        }
        val intent = Intent(composeRule.activity, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(NotificationRoutes.EXTRA_ROUTE, NotificationRoutes.WEEKLY_REPORT)
        }
        deliverWarmIntent(intent, retained = false)
        composeRule.waitForIdle()

        composeRule.onNodeWithText(AppStringsZh.childHome.ctaTodayMustDoTitle).assertIsDisplayed()
        assertFalse(hasNode(AppStringsZh.weeklyTracker.titleParent))
    }
}

/** Grants before the ActivityScenario rule launches MainActivity on Android 13+. */
private class NotificationPermissionRule : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val instrumentation = InstrumentationRegistry.getInstrumentation()
                val context = instrumentation.targetContext
                val output = instrumentation.uiAutomation.executeShellCommand(
                    "pm grant ${context.packageName} ${Manifest.permission.POST_NOTIFICATIONS}"
                )
                ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
                check(context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                    "POST_NOTIFICATIONS must be granted before MainActivity launches"
                }
            }
            base.evaluate()
        }
    }
}
