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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Test Lab 可用的权限矩阵腿（v3.3.6）。
 *
 * 与 [PermissionMatrixTest] 的分工：那一组对设备状态完全只读，状态由宿主 adb 在进程启动前设定，
 * 因此只能在连着 adb 的设备上覆盖四态。Firebase Test Lab 在「安装」与「运行」之间没有 adb 步骤，
 * 所以本类用**只升不降**的方式在进程内自建状态。
 *
 * 方向性是实测结论，不是假设（API 35，2026-12-10/11）：
 *
 * - 拒绝方向会杀进程：`pm revoke` → `Killing <pid>:com.hstudy.app (adj 0): permissions revoked`；
 *   `appops set … deny` → `Killing <pid>:com.hstudy.app (adj 0): schedule_exact_alarm revoked`。
 * - 授予方向不会：`pm grant` + `appops set … allow` 在同一进程内跑完 `OK (2 tests)`，
 *   读回为 `granted=true` / `allow`，运行期间无 kill。
 *
 * 因此四条腿的可达性是：
 *
 * | 腿 | 建立方式 | 可达性 |
 * |---|---|---|
 * | 设备默认（API 33+ 实测为 denied×deny） | 不动 | 任何设备 |
 * | denied×allow | `appops set … allow` | 任何 API 31+ 设备 |
 * | granted×allow | `pm grant` + `appops set … allow` | API 33+（通知权限自 33 起才是运行时权限） |
 * | granted×deny | `pm grant`，精确闹钟保持设备默认 | 仅 API 33+（31/32 上精确闹钟默认即 allow，够不到这条腿） |
 *
 * **每条腿都自带幂等的状态建立**，不依赖上一条腿留下的状态：Test Lab 用 Orchestrator 时每个用例起新进程，
 * 开启 `clearPackageData` 时权限会被重置。
 *
 * **mode 缺省即 `chain`**：Test Lab 控制台没有插桩参数字段（实测 2026-12-12：第 1/2 步、「其他选项」、
 * 设备选择弹窗都没有该字段），所以不带参数的运行是常态。默认走 chain 让无参数的全量跑自动覆盖
 * 默认腿 + denied×allow + granted×allow 三条；本地实测全量仍 `OK (238 tests)`、无外因 kill、终点
 * `granted=true` / `allow`，即升级没有破坏其它用例。
 * `-e mode notifOnly` 用于第四条腿 granted×deny，它与链式升级互斥，只能在带 adb 的设备上跑
 * （`scripts/permission_matrix.py --escalation`）。
 *
 * **a1 断言的是设备默认态**，所以在同一台设备上复跑前必须先复位：`pm clear` +
 * `appops set … SCHEDULE_EXACT_ALARM default`（驱动脚本已这么做；Test Lab 每个作业一台新设备，天然满足）。
 * 未复位的第二次运行会让 a1 失败——这是断言在起作用，不是缺陷。
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
@RunWith(AndroidJUnit4::class)
class PermissionMatrixEscalationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val controller = AndroidReminderPermissionController(context)
    private val mode: String = InstrumentationRegistry.getArguments().getString(ARG_MODE)?.trim()?.lowercase()
        ?: MODE_CHAIN

    /** 设备默认态：不做任何修改，只核对控制器与平台一致，并断言默认态本身。 */
    @Test
    fun a1_deviceDefaultState() {
        assumeTrue("only meaningful in $MODE_CHAIN mode", mode == MODE_CHAIN)
        assertLeg(expectedNotifications = null, expectedExact = null)
        platformNotificationsGranted()?.let {
            assertFalse("default POST_NOTIFICATIONS should be denied on a fresh install", it)
        }
        platformExactAlarmsAllowed()?.let { exact ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                assertFalse("default SCHEDULE_EXACT_ALARM should be denied for targetSdk 34 on API 33+", exact)
            } else {
                assertTrue("SCHEDULE_EXACT_ALARM is pre-granted on API 31/32", exact)
            }
        }
    }

    @Test
    fun a2_notificationsDeniedExactAllowed() {
        assumeTrue("only meaningful in $MODE_CHAIN mode", mode == MODE_CHAIN)
        allowExactAlarms()
        assertLeg(expectedNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) false else null, expectedExact = true)
    }

    @Test
    fun a3_notificationsGrantedExactAllowed() {
        assumeTrue("only meaningful in $MODE_CHAIN mode", mode == MODE_CHAIN)
        grantNotifications()
        allowExactAlarms()
        assertLeg(
            expectedNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) true else null,
            expectedExact = true,
        )
    }

    /** granted×deny：只授予通知，精确闹钟必须留在设备默认的拒绝态。 */
    @Test
    fun b1_notificationsGrantedExactDenied() {
        assumeTrue("only meaningful in $MODE_NOTIF_ONLY mode", mode == MODE_NOTIF_ONLY)
        assumeTrue(
            "exact alarms are pre-granted by default on API 31/32, so this leg is unreachable there",
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        )
        grantNotifications()
        assertLeg(expectedNotifications = true, expectedExact = false)
    }

    /**
     * 每条腿的共同断言：控制器与平台一致、期望态成立、调度与取消跟踪正确、番茄完成通知不抛异常。
     * 期望值传 null 表示该设备上这一项没有独立可核对的状态（API 33 以下的通知权限）。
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
            assertEquals("unexpected notification state for this leg", it, controller.status().notificationsGranted)
        }
        expectedExact?.let {
            assertEquals("unexpected exact-alarm state for this leg", it, controller.status().exactAlarmsGranted)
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
        assertFalse(
            "cancelling must drop the id from active tracking",
            trackedIds(kind).contains(id.toString()),
        )

        PomodoroAlarmReceiver().onReceive(
            context,
            Intent(context, PomodoroAlarmReceiver::class.java)
                .putExtra(PomodoroAlarmReceiver.EXTRA_TITLE, "permission matrix")
                .putExtra(PomodoroAlarmReceiver.EXTRA_BODY, "completion in this state"),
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

    private fun trackedIds(kind: ReminderKind): Set<String> =
        context.getSharedPreferences("hstudy_reminder_alarms", Context.MODE_PRIVATE)
            .getStringSet("ids_${kind.name}", emptySet())
            ?: emptySet()

    private fun shell(command: String) {
        val descriptor = instrumentation.uiAutomation.executeShellCommand(command)
        // 必须读完输出，否则命令可能阻塞在管道上。
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
    }

    companion object {
        const val ARG_MODE = "mode"
        const val MODE_CHAIN = "chain"
        const val MODE_NOTIF_ONLY = "notifonly"
    }
}
