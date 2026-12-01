package com.hstudy.app.platform

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runtime contract of the reminder-permission card on a real device: the status must mirror the
 * platform services, and every Settings hand-off must be an intent this device can actually fulfil.
 *
 * The Settings hand-off is asserted from the Intent the controller hands to the platform instead of
 * launching it: `Instrumentation.ActivityMonitor` only observes starts routed through the
 * Instrumentation, and the controller starts from the application context, so a launched Settings
 * activity is invisible to the monitor and its foreground state belongs to another process.
 */
@RunWith(AndroidJUnit4::class)
class ReminderPermissionRuntimeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun notificationStatusMirrorsSystemService() {
        val expected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        }
        assertEquals(expected, AndroidReminderPermissionController(context).status().notificationsGranted)
    }

    @Test
    fun exactAlarmStatusMirrorsAlarmManager() {
        val expected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        } else {
            true
        }
        assertEquals(expected, AndroidReminderPermissionController(context).status().exactAlarmsGranted)
    }

    @Test
    fun notificationSettingsOpensAppNotificationPage() {
        val recorder = RecordingContext(context)
        AndroidReminderPermissionController(recorder).openNotificationSettings()
        assertResolvableSettingsTarget(recorder.requireStarted(), Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    }

    @Test
    fun exactAlarmSettingsOpensExactAlarmPage() {
        val recorder = RecordingContext(context)
        AndroidReminderPermissionController(recorder).openExactAlarmSettings()
        val expectedAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
        } else {
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS
        }
        assertResolvableSettingsTarget(recorder.requireStarted(), expectedAction)
    }

    private fun assertResolvableSettingsTarget(intent: Intent, expectedAction: String) {
        val handler = intent.resolveActivity(context.packageManager)
        assertNotNull("Settings target has no handler on this device: $intent", handler)
        assertTrue(
            "Settings must be started with FLAG_ACTIVITY_NEW_TASK from a non-Activity context",
            intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0,
        )
        if (intent.action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
            assertEquals("package:${context.packageName}", intent.dataString)
        } else {
            assertEquals(expectedAction, intent.action)
            assertEquals(context.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
        }
    }

    private class RecordingContext(base: Context) : ContextWrapper(base) {
        var started: Intent? = null
            private set

        override fun startActivity(intent: Intent) {
            started = intent
        }

        override fun startActivity(intent: Intent, options: android.os.Bundle?) {
            started = intent
        }

        fun requireStarted(): Intent =
            checkNotNull(started) { "Controller did not request any Settings activity" }
    }
}
