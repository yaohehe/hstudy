package com.hstudy.app.platform

import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExactAlarmManifestTest {
    @Test fun useExactAlarmIsRemovedButScheduleExactAlarmRemains() {
        val manifest = readManifest()
        assertFalse(manifest.contains("android.permission.USE_EXACT_ALARM"))
        assertTrue(manifest.contains("android.permission.SCHEDULE_EXACT_ALARM"))
    }

    private fun readManifest(): String {
        val relative = "src/androidMain/AndroidManifest.xml"
        val candidates = listOf(relative, "composeApp/$relative", "../composeApp/$relative")
        return candidates.firstNotNullOfOrNull { path ->
            runCatching { FileSystem.SYSTEM.read(path.toPath()) { readUtf8() } }.getOrNull()
        } ?: error("AndroidManifest.xml not found from Gradle test working directory")
    }
}
