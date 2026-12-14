package com.hstudy.app.platform

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Test Lab 可用的权限矩阵腿（v3.3.6）。
 *
 * **本类只断言自己能够确立的东西。** 这不是风格偏好，而是被两次实测逼出来的：
 *
 * - 2026-12-13，`matrix-30ggs81smv414`（5 台虚拟设备，API 31/33/34/35/36）上本类失败：
 *   `AssertionError: default POST_NOTIFICATIONS should be denied on a fresh install`。
 *   原因是 **Test Lab 的安装态已经授予了 `POST_NOTIFICATIONS`**，而我拿本地 AVD `pm clear` 后读到的
 *   `granted=false` 当成了所有设备的普适默认态。API 31 之所以「通过」，只是因为 33 以下没有这个
 *   运行时权限、断言被跳过——那是假通过。
 * - 2026-12-10/11，拒绝方向会杀进程：`pm revoke` → `Killing <pid>:com.hstudy.app (adj 0):
 *   permissions revoked`；`appops set … deny` → `… schedule_exact_alarm revoked`。
 *   授予方向不会：`pm grant` + `appops set … allow` 在同一进程内跑完且读回生效。
 *
 * 两条合起来决定了可达性：本类只能**往上抬**状态，因此覆盖的是「一致性 + 抬升后生效」；
 * 任何以「拒绝态」为前提的腿都不属于本类，而属于宿主驱动的只读矩阵 [PermissionMatrixTest]——
 * 那里每条腿的状态由 adb 在进程启动前设好，并且有 `dumpsys` / `appops` 读回，设不成功就 SKIP。
 *
 * 也正因为 Test Lab 传不了插桩参数（实测 2026-12-12：向导第 1/2 步、「其他选项」、设备选择弹窗
 * 都没有该字段），本类**不需要任何参数就能跑**，全量套件里会自然执行。
 *
 * 与 [PermissionMatrixTest] 的分工：那一组对设备状态完全只读、由 adb 驱动，覆盖四态；
 * 这一组自己抬升状态，覆盖远程可达的部分。
 *
 * 故意不覆盖：相机（`FileRequestStore.readResult` 分不清「拒绝完成」与「尚未完成」，唯一可观测的
 * `observe` 又要等 Activity 走 `requestPermissions`，虚拟设备上可能弹系统对话框把用例挂住）。
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
@RunWith(AndroidJUnit4::class)
class PermissionMatrixEscalationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val controller = AndroidReminderPermissionController(context)

    /**
     * 起点态：不断言设备「应该」是哪一态——不同环境（本地 AVD / Test Lab / 真机）的安装默认值不同，
     * 而且授权策略会随版本变化。这里只断言唯一在任何环境下都必须成立的不变量：
     * **控制器读到的就是平台读到的**。
     */
    @Test
    fun a1_controllerAgreesWithPlatformAtStart() {
        assertLeg(expectedNotifications = null, expectedExact = null)
    }

    /**
     * 抬升精确闹钟：本用例自己 `appops set … allow`，所以 `exactAlarmsGranted` 必须为真——
     * 这是它能确立的。通知态它没有触碰，所以只断言「没被这次操作改变」，不断言它是什么。
     */
    @Test
    fun a2_allowExactAlarmIsVisibleAndChangesNothingElse() {
        val notificationsBefore = platformNotificationsGranted()
        allowExactAlarms()
        assertLeg(expectedNotifications = null, expectedExact = true)
        assertEquals(
            "raising the exact-alarm app-op must not change the notification permission",
            notificationsBefore,
            platformNotificationsGranted(),
        )
    }

    /**
     * 抬升两项能力：本用例自己 `pm grant` + `appops set … allow`，所以两者都必须为真。
     * API 33 以下没有 `POST_NOTIFICATIONS` 这个运行时权限，通知项由 [assertLeg] 自行跳过。
     */
    @Test
    fun a3_grantAndAllowAreBothVisible() {
        grantNotifications()
        allowExactAlarms()
        assertLeg(
            expectedNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) true else null,
            expectedExact = true,
        )
    }

    /**
     * 每条腿的共同断言：控制器与平台一致；期望值非 null 时才断言具体态（只传本用例自己确立的值）；
     * 调度注册后被跟踪、取消后清空；番茄完成通知在当前态下不抛异常。
     */
    private fun assertLeg(expectedNotifications: Boolean?, expectedExact: Boolean?) {
        val platformNotifications = platformNotificationsGranted()
        val platformExact = platformExactAlarmsAllowed()
        if (platformNotifications != null) {
            assertEquals(
                "controller must report exactly what the platform reports for notifications",
                platformNotifications,
                controller.status().notificationsGranted,
            )
        }
        if (platformExact != null) {
            assertEquals(
                "controller must report exactly what AlarmManager reports for exact alarms",
                platformExact,
                controller.status().exactAlarmsGranted,
            )
        }
        expectedNotifications?.let {
            assertEquals("this leg granted POST_NOTIFICATIONS, so it must read granted", it, controller.status().notificationsGranted)
        }
        expectedExact?.let {
            assertEquals("this leg allowed SCHEDULE_EXACT_ALARM, so it must read allowed", it, controller.status().exactAlarmsGranted)
        }

        val scheduler = AndroidNotificationScheduler(context)
        val id = 9_362
        val kind = ReminderKind.SCHEDULE
        scheduler.schedule(
            ScheduledReminder(
                id = id,
                kind = kind,
                hour = 3,
                minute = 4,
                title = "permission matrix",
                body = "notif=${controller.status().notificationsGranted} exact=${controller.status().exactAlarmsGranted}",
            )
        )
        assertTrue(
            "a registered alarm must be tracked as active in this state",
            trackedIds(kind).contains(id.toString()),
        )
        scheduler.cancel(id, kind)
        assertTrue(
            "cancelling must drop the id from active tracking",
            !trackedIds(kind).contains(id.toString()),
        )
    }

    /** API 33 以下控制器读的是 `areNotificationsEnabled()`，没有可交叉核对的平台值，所以返回 null。 */
    private fun platformNotificationsGranted(): Boolean? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            null
        }

    private fun platformExactAlarmsAllowed(): Boolean? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(AlarmManager::class.java)!!.canScheduleExactAlarms()
        } else {
            null
        }

    private fun grantNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        shell("pm grant ${context.packageName} ${Manifest.permission.POST_NOTIFICATIONS}")
    }

    private fun allowExactAlarms() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        shell("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow")
    }

    /**
     * 调度器私有的跟踪键；按字面量读，改名会让本用例失败——这正是我们要的契约保护。
     * 公开 API 只暴露 `schedule`/`cancel`，跟踪状态没有别的观测点。
     */
    private fun trackedIds(kind: ReminderKind): Set<String> =
        context.getSharedPreferences("hstudy_reminder_alarms", Context.MODE_PRIVATE)
            .getStringSet("ids_${kind.name}", emptySet())
            ?: emptySet()

    private fun shell(command: String) {
        val descriptor = instrumentation.uiAutomation.executeShellCommand(command)
        // 必须读完输出，否则命令可能阻塞在管道上。
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
    }
}
