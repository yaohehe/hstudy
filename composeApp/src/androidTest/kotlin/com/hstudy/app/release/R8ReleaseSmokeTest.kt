package com.hstudy.app.release

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hstudy.app.BuildConfig
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class R8ReleaseSmokeTest {
    @Test
    fun releaseKeepsBackupRoomAndPlatformComponents() {
        assumeFalse("R8 release smoke applies only to release builds", BuildConfig.DEBUG)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_PROVIDERS or PackageManager.GET_RECEIVERS
        val info = context.packageManager.getPackageInfo(context.packageName, flags)
        val activities = info.activities.orEmpty().map { it.name }
        val providers = info.providers.orEmpty().map { it.name }
        val receivers = info.receivers.orEmpty().map { it.name }

        assertTrue(activities.any { it.endsWith("CameraCaptureActivity") })
        assertTrue(activities.any { it.endsWith("FilePickerActivity") })
        assertTrue(providers.any { it.endsWith("FileProvider") || it.contains("FileProvider") })
        assertTrue(receivers.any { it.endsWith("PomodoroAlarmReceiver") })
        assertTrue(receivers.any { it.endsWith("WeeklyReportReceiver") })
        assertTrue(receivers.any { it.endsWith("ScheduleAlarmReceiver") })

        val nativeLibraries = File(context.applicationInfo.nativeLibraryDir).listFiles().orEmpty().map { it.name }
        assertTrue(nativeLibraries.any { it.contains("sqlite", ignoreCase = true) })
        Class.forName("com.hstudy.app.data.local.AppDatabase_Impl")
        Class.forName("com.hstudy.app.data.backup.BackupHelper\$DbBackupEnvelope")
    }
}
