package com.hstudy.app.platform

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class FileRequestStoreTest {
    private lateinit var directory: Path
    private lateinit var store: FileRequestStore
    private var now = 1_000_000L

    @BeforeTest fun setUp() {
        directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "hstudy-file-request-${platformUuid()}"
        FileSystem.SYSTEM.createDirectories(directory)
        store = FileRequestStore(FileSystem.SYSTEM, directory) { now }
    }

    @AfterTest fun tearDown() {
        FileSystem.SYSTEM.deleteRecursively(directory)
    }

    @Test fun completionIsVisibleAndConsumedExactlyOnce() = runBlocking {
        val request = store.create(FileRequestKind.CAMERA)
        store.complete(request.id, "/pictures/photo.jpg")

        assertEquals("/pictures/photo.jpg", store.observe(request.id).first())
        assertTrue(store.consume(request.id))
        assertFalse(store.consume(request.id))
        assertNull(store.readResult(request.id))
    }

    @Test fun duplicateCompletionKeepsFirstResult() = runBlocking {
        val request = store.create(FileRequestKind.FILE_PICK)
        store.complete(request.id, "first")
        store.complete(request.id, "second")

        assertEquals("first", store.observe(request.id).first())
    }

    @Test fun failureCompletesWithNull() = runBlocking {
        val request = store.create(FileRequestKind.FILE_PICK)
        store.fail(request.id, "cancelled")

        assertNull(store.observe(request.id).first())
    }

    @Test fun expiredRequestsAreRemoved() {
        val request = store.create(FileRequestKind.CAMERA)
        now += FileRequestStore.TTL_MILLIS + 1

        store.cleanupExpired()

        assertFalse(FileSystem.SYSTEM.exists(directory / request.id))
    }

    @Test fun requestMetadataSurvivesStoreRecreation() = runBlocking {
        val request = store.create(FileRequestKind.FILE_PICK)
        store.complete(request.id, "persisted")
        val recreated = FileRequestStore(FileSystem.SYSTEM, directory) { now }

        assertEquals("persisted", recreated.observe(request.id).first())
    }
}

@OptIn(ExperimentalUuidApi::class)
private fun platformUuid(): String = Uuid.random().toString()
