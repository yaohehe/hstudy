package com.hstudy.app.platform

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private class FakeCrashlyticsGateway : CrashlyticsGateway {
    val enabled = mutableListOf<Boolean>()
    val errors = mutableListOf<Throwable>()
    override fun setEnabled(enabled: Boolean) { this.enabled.add(enabled) }
    override fun record(error: Throwable) { errors.add(error) }
}

private class FakePerformanceGateway : PerformanceGateway {
    val enabled = mutableListOf<Boolean>()
    val traces = mutableListOf<String>()
    var starts = 0
    var stops = 0
    override fun setEnabled(enabled: Boolean) { this.enabled.add(enabled) }
    override fun startTrace(name: String): PerformanceTraceGateway {
        traces.add(name)
        return object : PerformanceTraceGateway {
            override fun start() { starts++ }
            override fun stop() { stops++ }
        }
    }
}

@RunWith(AndroidJUnit4::class)
class AndroidDiagnosticsPrivacyTest {
    private val crashlytics = FakeCrashlyticsGateway()
    private val performance = FakePerformanceGateway()
    private var crashlyticProviderCalls = 0
    private var performanceProviderCalls = 0

    @Before
    fun setup() {
        Platform.diagnostics = AndroidDiagnostics(
            crashlyticsProvider = { crashlyticProviderCalls++; crashlytics },
            performanceProvider = { performanceProviderCalls++; performance },
        )
    }

    @After
    fun teardown() {
        DiagnosticsReporter.setEnabled(false)
        Platform.diagnostics = NoopDiagnostics
    }

    @Test
    fun disabledBridgeDoesNotInitializeSdkGateways() {
        val bridge = AndroidDiagnostics(
            crashlyticsProvider = { crashlyticProviderCalls++; crashlytics },
            performanceProvider = { performanceProviderCalls++; performance },
        )
        bridge.setEnabled(false)
        bridge.recordNonFatal("backup", IllegalStateException("private"))
        bridge.startTrace("backup_restore")

        assertEquals(0, crashlyticProviderCalls)
        assertEquals(0, performanceProviderCalls)
        assertTrue(crashlytics.errors.isEmpty())
        assertTrue(performance.traces.isEmpty())
    }

    @Test
    fun enabledBridgeReceivesSanitizedErrorAndTraceLifecycle() {
        DiagnosticsReporter.setEnabled(true)
        DiagnosticsReporter.recordNonFatal("backup", IllegalStateException("token=secret D:/private.db"))
        DiagnosticsReporter.startTrace("backup_restore")?.stop()

        assertEquals(listOf(true), crashlytics.enabled)
        assertEquals(listOf(true), performance.enabled)
        assertEquals("Diagnostic: backup", crashlytics.errors.single().message)
        assertEquals(listOf("backup_restore"), performance.traces)
        assertEquals(1, performance.starts)
        assertEquals(1, performance.stops)
    }

    @Test
    fun firebaseCollectionDefaultsAreOffBeforePreferenceIsKnown() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val metadata = context.packageManager.getApplicationInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_META_DATA,
        ).metaData
        org.junit.Assert.assertFalse(metadata.getBoolean("firebase_analytics_collection_enabled"))
        org.junit.Assert.assertFalse(metadata.getBoolean("firebase_crashlytics_collection_enabled"))
        org.junit.Assert.assertFalse(metadata.getBoolean("firebase_performance_collection_enabled"))
    }

    @Test
    fun sdkInitializationFailureIsContained() {
        val bridge = AndroidDiagnostics(
            crashlyticsProvider = { error("crashlytics unavailable") },
            performanceProvider = { error("performance unavailable") },
        )
        bridge.setEnabled(true)
        bridge.recordNonFatal("startup", IllegalStateException("safe"))
        assertTrue(bridge.startTrace("app_start") == null)
    }
}
