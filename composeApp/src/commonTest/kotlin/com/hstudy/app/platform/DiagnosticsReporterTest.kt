package com.hstudy.app.platform

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeDiagnostics : Diagnostics {
    val enabledCalls = mutableListOf<Boolean>()
    val errors = mutableListOf<Pair<String, Throwable>>()
    val traces = mutableListOf<String>()
    var stopped = 0

    override fun setEnabled(enabled: Boolean) { enabledCalls.add(enabled) }
    override fun recordNonFatal(tag: String, error: Throwable) { errors.add(tag to error) }
    override fun startTrace(name: String): DiagnosticsTrace {
        traces.add(name)
        return object : DiagnosticsTrace {
            override fun stop() { stopped++ }
        }
    }

    fun clear() {
        enabledCalls.clear()
        errors.clear()
        traces.clear()
        stopped = 0
    }
}

class DiagnosticsReporterTest {
    private val fake = FakeDiagnostics()

    @BeforeTest
    fun setup() {
        Platform.diagnostics = fake
        DiagnosticsReporter.setEnabled(true)
        fake.clear()
    }

    @AfterTest
    fun teardown() {
        DiagnosticsReporter.setEnabled(false)
        Platform.diagnostics = NoopDiagnostics
    }

    @Test
    fun disabledReporterDoesNotRecordOrTrace() {
        DiagnosticsReporter.setEnabled(false)
        fake.clear()

        DiagnosticsReporter.recordNonFatal("backup", IllegalStateException("private"))
        DiagnosticsReporter.startTrace("backup_restore")?.stop()

        assertTrue(fake.errors.isEmpty())
        assertTrue(fake.traces.isEmpty())
        assertTrue(fake.enabledCalls.isEmpty())
    }

    @Test
    fun reenableDoesNotReplayDisabledEvents() {
        DiagnosticsReporter.setEnabled(false)
        DiagnosticsReporter.recordNonFatal("restore", IllegalStateException("private"))
        DiagnosticsReporter.startTrace("backup_restore")
        fake.clear()

        DiagnosticsReporter.setEnabled(true)

        assertEquals(listOf(true), fake.enabledCalls)
        assertTrue(fake.errors.isEmpty())
        assertTrue(fake.traces.isEmpty())
    }

    @Test
    fun onlyAllowlistedTagsAndTracesAreForwarded() {
        DiagnosticsReporter.recordNonFatal("migration", IllegalStateException("safe"))
        DiagnosticsReporter.recordNonFatal("credentials", IllegalStateException("secret"))
        DiagnosticsReporter.startTrace("app_start")?.stop()
        DiagnosticsReporter.startTrace("raw_sql")?.stop()

        assertEquals(listOf("migration"), fake.errors.map { it.first })
        assertEquals(listOf("app_start"), fake.traces)
        assertEquals(1, fake.stopped)
    }

    @Test
    fun nonFatalDropsMessagesCausesPathsAndForeignFrames() {
        val error = IllegalStateException(
            "token=abc https://example.test/private D:/private/backup.db",
            RuntimeException("inner secret"),
        ).apply {
            stackTrace = arrayOf(
                StackTraceElement("com.hstudy.app.data.backup.BackupHelper", "save", "BackupHelper.kt", 42),
                StackTraceElement("com.example.SecretSender", "send", "Secret.kt", 7),
            )
        }

        DiagnosticsReporter.recordNonFatal("backup", error)

        val sanitized = fake.errors.single().second
        assertEquals("Diagnostic: backup", sanitized.message)
        assertNull(sanitized.cause)
        assertEquals(1, sanitized.stackTrace.size)
        assertTrue(sanitized.stackTrace.all { it.className.startsWith("com.hstudy.app.") })
    }
}
