package com.hstudy.app.platform

internal actual fun sanitizeNonFatal(tag: String, error: Throwable): Throwable =
    IllegalStateException("Diagnostic: $tag").apply {
        stackTrace = error.stackTrace
            .filter { it.className.startsWith("com.hstudy.app.") }
            .toTypedArray()
    }
