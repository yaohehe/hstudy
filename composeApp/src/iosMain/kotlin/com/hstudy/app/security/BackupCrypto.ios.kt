@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.hstudy.app.security

import com.hstudy.app.iosbridge.HStudyAesEcbEncryptBlock
import com.hstudy.app.iosbridge.HStudyHmacSha256
import com.hstudy.app.iosbridge.HStudyPbkdf2Sha256
import com.hstudy.app.iosbridge.HStudyRandomBytes
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy

/**
 * iOS 侧原语，全部落在 CommonCrypto 的公共符号上（见 hstudyIosBridge.def）。
 *
 * 平台只提供「单块 AES」与「HMAC」两件事；CTR 组装与 encrypt-then-MAC 都在 common 侧，
 * 因此本文件不含任何模式化/流式 AEAD 约定。上一版的 GCM 流式调用编译过但结果与 OpenSSL 不符
 * （handoff §46），那种歧义已经整段移出 iOS。
 *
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

    actual fun aesBlockEncrypt(key: ByteArray, block: ByteArray): ByteArray? {
        if (key.size != BACKUP_AES_KEY_BYTES || block.size != BACKUP_AES_BLOCK_BYTES) return null
        return HStudyAesEcbEncryptBlock(key.toNSData(), block.toNSData())?.toByteArray()
            ?.takeIf { it.size == BACKUP_AES_BLOCK_BYTES }
    }

    actual fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray? {
        // 空 key 在双端都算非法（Android 的 SecretKeySpec 同样拒绝），保持契约一致。
        if (key.isEmpty()) return null
        return HStudyHmacSha256(key.toNSData(), data.toNSData())?.toByteArray()
            ?.takeIf { it.size == BACKUP_HMAC_TAG_BYTES }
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
    // 固定到 addressOf(0)，与 toNSData 用同一套已被 CI 证可用的 cinterop 写法。
    return ByteArray(size).also { dest ->
        dest.usePinned { pinned -> memcpy(pinned.addressOf(0), source, size.toULong()) }
    }
}
