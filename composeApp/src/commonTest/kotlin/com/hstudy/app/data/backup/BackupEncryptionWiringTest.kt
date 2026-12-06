package com.hstudy.app.data.backup

import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 备份导出/导入的加密接线（P0-2 Step 3a）。
 *
 * 信封自身的密码学契约由 BackupEnvelopeTest 守；这里只守接线：导出产物不得是可读明文、
 * 导入必须过口令、v1 明文备份仍可导入但必须被标记（否则用户以为自己已有加密备份）。
 * 用 FakeValidator 把 SQLite 排除在外，校验器行为由它自己的契约测试与 instrumentation 负责。
 */
class BackupEncryptionWiringTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path
    private lateinit var backupPath: Path

    private val marker = "MARKER-TASK-TITLE-XYZ"

    /**
     * 以真实 SQLite 魔数开始（结尾的 NUL 用 Char(0) 现场拼，源码里不留裸 NUL 字节）。
     * 明文含可识别串，便于断言它没有漏进导出结果。
     */
    private val dbBytes: ByteArray =
        (buildString { append("SQLite format 3"); append(Char(0)); append(marker) }).encodeToByteArray() +
            ByteArray(48) { (it % 251).toByte() }

    private fun helper(validator: SqliteBackupValidator = AcceptAllValidator) = BackupHelper(
        fs = fs,
        liveDbPath = dir / "live.db",
        backupPath = backupPath,
        validator = validator,
        closeDatabase = {},
        reopenDatabase = {},
    )

    // 嵌套 object 拿不到实例成员，这里直接用 SYSTEM；校验器的 fs 是 private，也不该被外部遮蔽。
    private object AcceptAllValidator : SqliteBackupValidator() {
        override fun validate(path: Path): Boolean = FileSystem.SYSTEM.exists(path)
    }

    private object RejectAllValidator : SqliteBackupValidator() {
        override fun validate(path: Path): Boolean = false
    }

    @OptIn(kotlin.uuid.ExperimentalUuidApi::class)
    @BeforeTest
    fun setUp() {
        dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "hstudy-backup-wiring-${kotlin.uuid.Uuid.random()}"
        fs.createDirectories(dir)
        backupPath = dir / "hstudy_backup.db"
        fs.write(backupPath) { write(dbBytes) }
    }

    @AfterTest
    fun tearDown() {
        runCatching { fs.deleteRecursively(dir) }
    }

    @Test
    fun sealProducesNoReadablePlaintextAndReturnsTheRecoveryCodeOnce() {
        val sealed = helper().sealBackup("Pw-1").getOrThrow()

        assertFalse(sealed.json.contains(marker), "导出内容不得含数据库明文")
        assertFalse(sealed.json.contains("SQLite"), "导出内容不得含 SQLite 魔数")
        assertFalse(sealed.json.contains("Pw-1"), "导出内容不得含家长密码")
        assertFalse(sealed.json.contains(sealed.recoveryCode), "导出内容不得含恢复码")
        assertTrue(sealed.json.contains("\"version\":2"), "导出必须是 v2 信封")
        assertEquals(20, sealed.recoveryCode.length)
    }

    @Test
    fun sealWithoutParentPasswordStillYieldsOpenableBackup() {
        val sealed = helper().sealBackup(null).getOrThrow()
        val outcome = helper().importBackup(sealed.json, sealed.recoveryCode).getOrThrow()

        assertFalse(outcome.legacyPlaintext)
        assertContentEquals(dbBytes, fs.read(backupPath) { readByteArray() })
    }

    @Test
    fun importAcceptsEitherSlotSecret() {
        val sealed = helper().sealBackup("Pw-2").getOrThrow()
        val wipe = { fs.write(backupPath) { write(ByteArray(dbBytes.size) { 0x7f }) } }

        wipe()
        assertTrue(helper().importBackup(sealed.json, "Pw-2").isSuccess)
        wipe()
        assertTrue(helper().importBackup(sealed.json, sealed.recoveryCode).isSuccess)
        assertContentEquals(dbBytes, fs.read(backupPath) { readByteArray() })
    }

    @Test
    fun wrongSecretFailsAndLeavesExistingBackupBytesIntact() {
        val sealed = helper().sealBackup("Pw-3").getOrThrow()
        val sentinel = ByteArray(dbBytes.size) { 0x2a }
        fs.write(backupPath) { write(sentinel) }

        assertTrue(helper().importBackup(sealed.json, "guess").isFailure)
        assertTrue(helper().importBackup(sealed.json, null).isFailure)
        assertContentEquals(sentinel, fs.read(backupPath) { readByteArray() }, "失败不得改动现有备份")
    }

    @Test
    fun legacyV1EnvelopeStillImportsButIsFlagged() {
        val legacy = """{"type":"hstudy_db_backup","version":1,"data":""" +
            """"${dbBytes.toByteString().base64()}"}"""

        val outcome = helper().importBackup(legacy, null).getOrThrow()

        assertTrue(outcome.legacyPlaintext, "v1 明文备份必须被标记，供 UI 提示重新导出")
        assertContentEquals(dbBytes, fs.read(backupPath) { readByteArray() })
    }

    @Test
    fun unknownVersionAndGarbageAreRejected() {
        val sealed = helper().sealBackup("Pw-4").getOrThrow()
        val future = sealed.json.replace("\"version\":2", "\"version\":9")

        assertTrue(helper().importBackup(future, "Pw-4").isFailure)
        assertTrue(helper().importBackup("not json", "Pw-4").isFailure)
    }

    @Test
    fun validatorRejectionStillBlocksInstallAfterSuccessfulDecrypt() {
        // 解密成功不等于能安装：schema 校验这一步绝不能因为加密而被跳过。
        val sealed = helper().sealBackup("Pw-5").getOrThrow()
        val sentinel = ByteArray(dbBytes.size) { 0x2b }
        fs.write(backupPath) { write(sentinel) }

        assertTrue(helper(RejectAllValidator).importBackup(sealed.json, "Pw-5").isFailure)
        assertContentEquals(sentinel, fs.read(backupPath) { readByteArray() })
    }

    @Test
    fun sealFailsWhenThereIsNoLocalSnapshot() {
        fs.delete(backupPath)
        assertTrue(helper().sealBackup("Pw-6").isFailure)
    }
}


