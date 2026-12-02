package com.hstudy.app.platform

import android.content.Context
import java.io.File
import okio.FileSystem
import okio.Path.Companion.toPath

class AndroidFileRequestStore private constructor(
    private val delegate: FileRequestStore,
) {
    fun create(kind: FileRequestKind): FileRequest = delegate.create(kind)
    fun complete(id: String, text: String?) = delegate.complete(id, text)
    fun fail(id: String, message: String) = delegate.fail(id, message)
    fun observe(id: String) = delegate.observe(id)
    fun consume(id: String): Boolean = delegate.consume(id)
    fun readResult(id: String): String? = delegate.readResult(id)
    fun cleanupExpired() = delegate.cleanupExpired()

    companion object {
        @Volatile private var instance: AndroidFileRequestStore? = null

        fun get(context: Context): AndroidFileRequestStore = instance ?: synchronized(this) {
            instance ?: AndroidFileRequestStore(
                FileRequestStore(
                    fs = FileSystem.SYSTEM,
                    baseDir = File(context.applicationContext.filesDir, "file_requests").path.toPath(),
                )
            ).also { instance = it }
        }
    }
}
