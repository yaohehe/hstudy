@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.hstudy.app.security

import com.hstudy.app.iosbridge.HStudyAesGcmDecrypt
import com.hstudy.app.iosbridge.HStudyAesGcmEncrypt
import com.hstudy.app.iosbridge.HStudyPbkdf2Sha256
import com.hstudy.app.iosbridge.HStudyRandomBytes
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy

/**
 * iOS 侧原语全部落在 CommonCrypto（见 hstudyIosBridge.def）。
 *
 * 本文件在 Windows 工作机上无法编译：Kotlin/Native 工具链只在 macOS CI 上跑，
 * 因此这里只保证「与 Android 共用同一批 known-answer 向量」，实际证实要等 CI 的 iOS 腿。
 * 失败路径一律返回 null / 抛不可继续的环境异常，错误信息不含任何密钥材料。
 */
internal actual object BackupCryptoPrimitive {
    actual fun randomBytes(count: Int): ByteArray =
        HStudyRandomBytes(count.toULong())?.toByteArray()
            ?: throw IllegalStateException("iOS CSPRNG unavailable")

    actual fun pbkdf2Sha256(
        secret: String,
        salt: ByteArray,
        iterations: Int,
        outputBytes: Int,
    ): ByteArray {
        val derived = HStudyPbkdf2Sha256(
            secret.encodeToByteArray().toNSData(),
            salt.toNSData(),
            iterations.toUInt(),
            outputBytes.toULong(),
        )?.toByteArray() ?: throw IllegalStateException("Key derivation failed")
        check(derived.size == outputBytes) { "Derived key length mismatch" }
        return derived
    }

    actual fun aesGcmEncrypt(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        plaintext: ByteArray,
    ): BackupGcmResult? {
        if (key.size != BACKUP_AES_KEY_BYTES || iv.size != BACKUP_GCM_IV_BYTES) return null
        val blob = HStudyAesGcmEncrypt(
            key.toNSData(),
            iv.toNSData(),
            aad.toNSData(),
            plaintext.toNSData(),
        )?.toByteArray() ?: return null
        if (blob.size < BACKUP_GCM_TAG_BYTES) return null
        // 桥内部返回 ct||tag，这里立刻切回分离形态（契约：上层永远看不到拼接字节）。
        val split = blob.size - BACKUP_GCM_TAG_BYTES
        return BackupGcmResult(
            ciphertext = blob.copyOfRange(0, split),
            tag = blob.copyOfRange(split, blob.size),
        )
    }

    actual fun aesGcmDecrypt(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        ciphertext: ByteArray,
        tag: ByteArray,
    ): ByteArray? {
        if (key.size != BACKUP_AES_KEY_BYTES || iv.size != BACKUP_GCM_IV_BYTES) return null
        if (tag.size != BACKUP_GCM_TAG_BYTES) return null
        return HStudyAesGcmDecrypt(
            key.toNSData(),
            iv.toNSData(),
            aad.toNSData(),
            ciphertext.toNSData(),
            tag.toNSData(),
        )?.toByteArray()
    }
}

private val EMPTY_DATA: NSData = ByteArray(1).usePinned {
    NSData.create(bytes = it.addressOf(0), length = 0uL)
}

private fun ByteArray.toNSData(): NSData = if (isEmpty()) {
    EMPTY_DATA
} else {
    usePinned { pinned -> NSData.create(bytes = pinned.addressOf(0), length = size.toULong()) }
}

private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    val source = bytes() ?: return ByteArray(0)
    // 不用 ByteArray.ref：该扩展在本 Kotlin 版本不存在（CI 实测 Unresolved reference 'ref'）。
    // 固定到 addressOf(0) 与 toNSData 用同一套已证实可用的 cinterop 写法。
    return ByteArray(size).also { dest ->
        dest.usePinned { pinned -> memcpy(pinned.addressOf(0), source, size.toULong()) }
    }
}
