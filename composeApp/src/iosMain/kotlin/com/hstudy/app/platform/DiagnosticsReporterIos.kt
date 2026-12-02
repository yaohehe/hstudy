package com.hstudy.app.platform

internal actual fun sanitizeNonFatal(
    tag: String,
    @Suppress("UNUSED_PARAMETER") error: Throwable,
): Throwable = IllegalStateException("Diagnostic: $tag")
