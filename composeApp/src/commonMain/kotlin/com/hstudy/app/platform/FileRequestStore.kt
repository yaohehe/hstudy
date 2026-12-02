package com.hstudy.app.platform

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import okio.FileSystem
import okio.Path
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

enum class FileRequestKind { CAMERA, FILE_PICK }

data class FileRequest(
    val id: String,
    val kind: FileRequestKind,
    val createdAtMillis: Long,
)

private data class StoredOutcome(val present: Boolean, val value: String?)

class FileRequestStore(
    private val fs: FileSystem,
    private val baseDir: Path,
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    companion object {
        const val TTL_MILLIS = 24L * 60L * 60L * 1000L
        private const val METADATA = "request.txt"
        private const val RESULT = "result.txt"
        private const val NULL_RESULT = "result.null"
    }

    private val results = MutableStateFlow<Map<String, String?>>(emptyMap())

    @OptIn(ExperimentalUuidApi::class)
    fun create(kind: FileRequestKind): FileRequest {
        cleanupExpired()
        val request = FileRequest(Uuid.random().toString(), kind, clock())
        val directory = baseDir / request.id
        fs.createDirectories(directory)
        atomicWrite(directory / METADATA, "${kind.name}\n${request.createdAtMillis}")
        return request
    }

    fun complete(id: String, text: String?) {
        val directory = baseDir / id
        if (!fs.exists(directory / METADATA)) return
        if (readOutcome(id).present) return
        if (text == null) {
            atomicWrite(directory / NULL_RESULT, "")
        } else {
            atomicWrite(directory / RESULT, text)
        }
        results.value = results.value + (id to text)
    }

    fun fail(id: String, message: String) = complete(id, null)

    fun observe(id: String): Flow<String?> = channelFlow {
        val initial = readOutcome(id)
        if (initial.present) trySend(initial.value)
        val collector = launch {
            results.collect { values ->
                if (values.containsKey(id)) trySend(values[id])
            }
        }
        awaitClose { collector.cancel() }
    }

    fun consume(id: String): Boolean {
        val directory = baseDir / id
        val existed = fs.exists(directory)
        if (existed) fs.deleteRecursively(directory)
        results.value = results.value - id
        return existed
    }

    fun readResult(id: String): String? = readOutcome(id).value

    fun cleanupExpired(nowMillis: Long = clock()) {
        if (!fs.exists(baseDir)) return
        fs.list(baseDir).forEach { directory ->
            val metadata = directory / METADATA
            if (!fs.exists(metadata)) return@forEach
            val createdAt = runCatching {
                fs.read(metadata) { readUtf8() }.lineSequence().last().toLong()
            }.getOrNull() ?: return@forEach
            if (nowMillis - createdAt > TTL_MILLIS) {
                fs.deleteRecursively(directory)
                results.value = results.value - directory.name
            }
        }
    }

    private fun readOutcome(id: String): StoredOutcome {
        val directory = baseDir / id
        if (fs.exists(directory / NULL_RESULT)) return StoredOutcome(true, null)
        val result = directory / RESULT
        if (!fs.exists(result)) return StoredOutcome(false, null)
        return StoredOutcome(true, fs.read(result) { readUtf8() })
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun atomicWrite(target: Path, content: String) {
        fs.createDirectories(target.parent!!)
        val temporary = target.parent!! / "${target.name}.${Uuid.random()}.tmp"
        try {
            fs.write(temporary) { writeUtf8(content) }
            fs.atomicMove(temporary, target)
        } catch (error: Throwable) {
            runCatching { fs.delete(temporary) }
            throw error
        }
    }
}
