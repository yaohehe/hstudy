package com.hstudy.app.security

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Android/JVM 侧原语。只实现两个最基础的公共运算（单块 AES 与 HMAC），
 * CTR 组装与 ETM 都在 common 侧（见 BackupCrypto.kt 的分工说明）。
 */
internal actual object BackupCryptoPrimitive {
    private val secureRandom = SecureRandom()

    actual fun randomBytes(count: Int): ByteArray = ByteArray(count).also { secureRandom.nextBytes(it) }

    actual fun pbkdf2Sha256(secret: String, salt: ByteArray, iterations: Int, outputBytes: Int): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, outputBytes * 8)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    actual fun aesBlockEncrypt(key: ByteArray, block: ByteArray): ByteArray? {
        if (key.size != BACKUP_AES_KEY_BYTES || block.size != BACKUP_AES_BLOCK_BYTES) return null
        return try {
            val cipher = Cipher.getInstance("AES/ECB/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
            cipher.doFinal(block).takeIf { it.size == BACKUP_AES_BLOCK_BYTES }
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    actual fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray? {
        // SecretKeySpec 拒绝空 key；本设计的 MAC 密钥恒为 32B，空 key 属调用方错误而非边界。
        if (key.isEmpty()) return null
        return try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(key, "HmacSHA256"))
            mac.doFinal(data).takeIf { it.size == BACKUP_HMAC_TAG_BYTES }
        } catch (_: GeneralSecurityException) {
            null
        }
    }
}
