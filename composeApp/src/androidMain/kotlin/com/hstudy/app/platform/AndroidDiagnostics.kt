package com.hstudy.app.platform

import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance
import com.google.firebase.perf.metrics.Trace

internal interface CrashlyticsGateway {
    fun setEnabled(enabled: Boolean)
    fun record(error: Throwable)
}

internal interface PerformanceGateway {
    fun setEnabled(enabled: Boolean)
    fun startTrace(name: String): PerformanceTraceGateway?
}

internal interface PerformanceTraceGateway {
    fun start()
    fun stop()
}

private class FirebaseCrashlyticsGateway : CrashlyticsGateway {
    private val crashlytics = FirebaseCrashlytics.getInstance()

    override fun setEnabled(enabled: Boolean) {
        crashlytics.setCrashlyticsCollectionEnabled(enabled)
    }

    override fun record(error: Throwable) {
        crashlytics.recordException(error)
    }
}

private class FirebasePerformanceGateway : PerformanceGateway {
    private val performance = FirebasePerformance.getInstance()

    override fun setEnabled(enabled: Boolean) {
        performance.isPerformanceCollectionEnabled = enabled
    }

    override fun startTrace(name: String): PerformanceTraceGateway? =
        performance.newTrace(name)?.let { trace -> FirebaseTraceGateway(trace) }
}

private class FirebaseTraceGateway(private val trace: Trace) : PerformanceTraceGateway {
    override fun start() = trace.start()
    override fun stop() = trace.stop()
}

internal class AndroidDiagnostics(
    private val crashlyticsProvider: () -> CrashlyticsGateway = ::FirebaseCrashlyticsGateway,
    private val performanceProvider: () -> PerformanceGateway = ::FirebasePerformanceGateway,
) : Diagnostics {
    private var active = false
    private var crashlytics: CrashlyticsGateway? = null
    private var performance: PerformanceGateway? = null

    override fun setEnabled(enabled: Boolean) {
        if (!enabled) {
            if (active) {
                runCatching { crashlytics?.setEnabled(false) }
                runCatching { performance?.setEnabled(false) }
            }
            active = false
            return
        }
        if (!active) {
            crashlytics = runCatching(crashlyticsProvider).getOrNull()
            performance = runCatching(performanceProvider).getOrNull()
            active = crashlytics != null || performance != null
        }
        runCatching { crashlytics?.setEnabled(true) }
        runCatching { performance?.setEnabled(true) }
    }

    override fun recordNonFatal(tag: String, error: Throwable) {
        if (!active) return
        runCatching { crashlytics?.record(error) }
    }

    override fun startTrace(name: String): DiagnosticsTrace? {
        if (!active) return null
        val trace = runCatching { performance?.startTrace(name) }.getOrNull() ?: return null
        runCatching { trace.start() }
        return object : DiagnosticsTrace {
            override fun stop() {
                runCatching { trace.stop() }
            }
        }
    }
}
