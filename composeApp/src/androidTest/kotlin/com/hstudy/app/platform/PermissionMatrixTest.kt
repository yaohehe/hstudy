package com.hstudy.app.platform

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 权限矩阵（v3.3.6）。
 *
 * **本类刻意不修改任何设备状态**，这是实测逼出来的约束，不是保守选择：把一项已授予的能力改成拒绝，
 * 系统会立刻杀掉持有它的进程。两条独立实测记录（API 35 模拟器，2026-12-10）：
 *
 * - `pm revoke <pkg> POST_NOTIFICATIONS` → `ActivityManager: Killing <pid>:com.hstudy.app (adj 0): permissions revoked`
 * - `appops set <pkg> SCHEDULE_EXACT_ALARM deny` → `ActivityManager: Killing <pid>:com.hstudy.app (adj 0): schedule_exact_alarm revoked`
 *
 * 而插桩进程**就是**被测应用进程，所以任何一种「用例内自己关掉权限」的写法都只会得到
 * `INSTRUMENTATION_RESULT: shortMsg=Process crashed.`（crash 缓冲为空、没有 FATAL 栈——是外部 kill）。
 * 方向相反的动作（grant / appops allow）不杀进程，但只测授予态等于没测降级态。
 *
 * 因此状态由宿主在进程启动前设定，用例只核对与断言行为。宿主驱动见
 * `scripts/permission_matrix.py`，它按四种组合各起一次插桩并传
 * `-e notificationState granted|denied` 与 `-e exactAlarmState allow|deny`。
 * 省略参数时（例如 Firebase Test Lab 的单次运行），本类只断言「应用读到的状态与平台一致」，
 * 不声称覆盖了哪一态——Test Lab 的默认态实测是两者皆拒绝，那本身就是矩阵里最有价值的一条腿。
 *
 * 与 [ReminderPermissionRuntimeTest] 的分工：那一组只覆盖 `status()` 与两个设置页 Intent；
 * 这一组补的是**跨状态**的一致性，以及拒绝态下降度注册仍被正确跟踪。
 *
 * 故意不覆盖：相机（`FileRequestStore.readResult` 分不清「拒绝完成」与「尚未完成」，唯一可观测的
 * `observe` 又要等 Activity 走 `requestPermissions`，虚拟设备上可能弹系统对话框把用例挂住）。
 */
@RunWith(AndroidJUnit4::class)
class PermissionMatrixTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val controller = AndroidReminderPermissionController(context)
    private val args = InstrumentationRegistry.getArguments()

    @Test
    fun notificationStatusAgreesWithPlatform() {
        assumeTrue(
            "below API 33 the controller reads areNotificationsEnabled(), which has no independent " +
                "platform value to cross-check against",
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        )
        val platformGranted =
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        assertEquals(
            "the controller must report exactly what the platform reports",
            platformGranted,
            controller.status().notificationsGranted,
        )
        when (val expected = args.getString(ARG_NOTIFICATION_STATE)?.trim()?.lowercase()) {
            STATE_GRANTED -> assertTrue("driver requested $STATE_GRANTED", platformGranted)
            STATE_DENIED -> assertFalse("driver requested $STATE_DENIED", platformGranted)
            null -> Unit
            else -> throw AssertionError("unknown $ARG_NOTIFICATION_STATE=$expected")
        }
    }

    /**
     * 精确闹钟的读法必须与 `AlarmManager.canScheduleExactAlarms()` 一致；这条在 API 31 以下无意义
     * （控制器在那儿恒返回 true），所以直接跳过而不是伪造期望。
     */
    @Test
    fun exactAlarmStatusAgreesWithAlarmManager() {
        assumeTrue(
            "SCHEDULE_EXACT_ALARM only exists from API 31",
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        )
        val platformCanSchedule =
            context.getSystemService(AlarmManager::class.java)!!.canScheduleExactAlarms()
        assertEquals(
            "the controller must report exactly what AlarmManager reports",
            platformCanSchedule,
            controller.status().exactAlarmsGranted,
        )
        when (val expected = args.getString(ARG_EXACT_ALARM_STATE)?.trim()?.lowercase()) {
            STATE_ALLOW -> assertTrue("driver requested $STATE_ALLOW", platformCanSchedule)
            STATE_DENY -> assertFalse("driver requested $STATE_DENY", platformCanSchedule)
            null -> Unit
            else -> throw AssertionError("unknown $ARG_EXACT_ALARM_STATE=$expected")
        }
    }

    /**
     * 无论当前是哪一态，调度都必须完成注册并纳入跟踪，取消后跟踪必须清空。
     * 拒绝态下的这一条就是真实降级路径（`NotificationSchedulerTest` 覆盖的是注入的 SecurityException）。
     * `schedule()` 不返回结果，注册成功与否唯一的观测点是跟踪键。
     */
    @Test
    fun schedulingTracksAndCancellingUntracksInCurrentState() {
        val scheduler = AndroidNotificationScheduler(context)
        val id = 9_361
        val kind = ReminderKind.SCHEDULE
        val grantedBefore = controller.status().exactAlarmsGranted
        val reminder = ScheduledReminder(
            id = id,
            kind = kind,
            hour = 3,
            minute = 4,
            title = "permission matrix",
            body = "exact alarms ${if (grantedBefore) "granted" else "denied"}",
        )

        scheduler.schedule(reminder)
        assertTrue(
            "a registered alarm must be tracked as active in the " +
                (if (grantedBefore) "granted" else "denied") + " state",
            trackedIds(kind).contains(id.toString()),
        )

        scheduler.cancel(id, kind)
        assertFalse(
            "cancelling must drop the id from active tracking",
            trackedIds(kind).contains(id.toString()),
        )
        assertEquals(
            "the matrix must not observe a permission transition",
            grantedBefore,
            controller.status().exactAlarmsGranted,
        )
    }

    /**
     * 实测记录：未授予 `POST_NOTIFICATIONS` 时 `NotificationManager.notify` 不抛 SecurityException
     * （系统静默丢弃），所以 `PomodoroAlarmReceiver` 没有 catch 也不会崩。这条在任何态下都跑，
     * 用当前态而不是去构造态。
     */
    @Test
    fun pomodoroCompletionDoesNotThrowInCurrentNotificationState() {
        val intent = Intent(context, PomodoroAlarmReceiver::class.java)
            .putExtra(PomodoroAlarmReceiver.EXTRA_TITLE, "permission matrix")
            .putExtra(PomodoroAlarmReceiver.EXTRA_BODY, "completion in current state")
        PomodoroAlarmReceiver().onReceive(context, intent)
    }

    /**
     * 调度器私有的跟踪键；这里按字面量读，改名会让本用例失败——这正是我们要的契约保护。
     * 公开 API 只暴露 `schedule`/`cancel`，跟踪状态没有别的观测点。
     */
    private fun trackedIds(kind: ReminderKind): Set<String> =
        context.getSharedPreferences("hstudy_reminder_alarms", Context.MODE_PRIVATE)
            .getStringSet("ids_${kind.name}", emptySet())
            ?: emptySet()

    companion object {
        const val ARG_NOTIFICATION_STATE = "notificationState"
        const val ARG_EXACT_ALARM_STATE = "exactAlarmState"
        const val STATE_GRANTED = "granted"
        const val STATE_DENIED = "denied"
        const val STATE_ALLOW = "allow"
        const val STATE_DENY = "deny"
    }
}
