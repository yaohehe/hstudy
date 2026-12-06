package com.hstudy.app.security

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val GCM_TAG_BITS = BACKUP_GCM_TAG_BYTES * 8

internal actual object BackupCryptoPrimitive {
    private val secureRandom = SecureRandom()

    actual fun randomBytes(count: Int): ByteArray =
        ByteArray(count).also { secureRandom.nextBytes(it) }

    actual fun pbkdf2Sha256(
        secret: String,
        salt: ByteArray,
        iterations: Int,
        outputBytes: Int,
    ): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, outputBytes * 8)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    actual fun aesGcmEncrypt(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        plaintext: ByteArray,
    ): BackupGcmResult? {
        if (key.size != BACKUP_AES_KEY_BYTES || iv.size != BACKUP_GCM_IV_BYTES) return null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            }
            if (aad.isNotEmpty()) cipher.updateAAD(aad)
            // JCE 的 GCM 输出是 ct||tag，这里按契约切开，绝不把拼接形态交给上层。
            val output = cipher.doFinal(plaintext)
            if (output.size < BACKUP_GCM_TAG_BYTES) return null
            val split = output.size - BACKUP_GCM_TAG_BYTES
            BackupGcmResult(
                ciphertext = output.copyOfRange(0, split),
                tag = output.copyOfRange(split, output.size),
            )
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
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
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            }
            if (aad.isNotEmpty()) cipher.updateAAD(aad)
            // 认证失败时 doFinal 抛 AEADBadTagException（GeneralSecurityException 子类），
            // 明文不会离开这个方法，因此失败路径没有可清零的返回值。
            cipher.doFinal(ciphertext + tag)
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
