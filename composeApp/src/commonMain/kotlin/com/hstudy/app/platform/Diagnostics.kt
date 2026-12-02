package com.hstudy.app.platform

interface Diagnostics {
    fun setEnabled(enabled: Boolean)
    fun recordNonFatal(tag: String, error: Throwable)
    fun startTrace(name: String): DiagnosticsTrace?
}

interface DiagnosticsTrace {
    fun stop()
}

object NoopDiagnostics : Diagnostics {
    override fun setEnabled(enabled: Boolean) = Unit
    override fun recordNonFatal(tag: String, error: Throwable) = Unit
    override fun startTrace(name: String): DiagnosticsTrace? = null
}
