package com.hstudy.app.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiagnosticsNonFatalSanitizeTest {
    @Test
    fun keepsOnlyAppFrames() {
        val error = IllegalStateException("token=abc D:/private/backup.db").apply {
            stackTrace = arrayOf(
                StackTraceElement("com.hstudy.app.data.backup.BackupHelper", "save", "BackupHelper.kt", 42),
                StackTraceElement("com.example.SecretSender", "send", "Secret.kt", 7),
            )
        }

        val sanitized = sanitizeNonFatal("backup", error)

        assertEquals(1, sanitized.stackTrace.size)
        assertTrue(sanitized.stackTrace.all { it.className.startsWith("com.hstudy.app.") })
    }
}
