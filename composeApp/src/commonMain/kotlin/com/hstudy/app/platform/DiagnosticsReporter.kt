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
        val sanitized = IllegalStateException("Diagnostic: $tag").apply {
            stackTrace = error.stackTrace
                .filter { it.className.startsWith("com.hstudy.app.") }
                .toTypedArray()
        }
        Platform.diagnostics.recordNonFatal(tag, sanitized)
    }

    fun startTrace(name: String): DiagnosticsTrace? {
        if (!enabled || name !in allowedTraces) return null
        return Platform.diagnostics.startTrace(name)
    }
}
