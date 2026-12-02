package com.hstudy.app.platform

object DiagnosticsReporter {
    private var enabled = false
    private val allowedTags = setOf("migration", "backup", "restore", "sync", "startup", "ui")
    private val allowedTraces = setOf("app_start", "child_home", "task_list", "backup_restore")

    fun setEnabled(value: Boolean) {
        enabled = value
        Platform.diagnostics.setEnabled(value)
    }

    fun recordNonFatal(tag: String, error: Throwable) {
        if (!enabled || tag !in allowedTags) return
        Platform.diagnostics.recordNonFatal(tag, sanitizeNonFatal(tag, error))
    }

    fun startTrace(name: String): DiagnosticsTrace? {
        if (!enabled || name !in allowedTraces) return null
        return Platform.diagnostics.startTrace(name)
    }
}

/**
 * `Throwable.stackTrace` can be read and written on the JVM but is a private `NativePtrArray` on
 * Kotlin/Native, so the frame whitelist is per platform. Android copies only the app frames; iOS
 * attaches none, because a synthetic throwable there cannot receive frames and copying them would
 * leak. Neither path may forward the original message or cause.
 */
internal expect fun sanitizeNonFatal(tag: String, error: Throwable): Throwable
