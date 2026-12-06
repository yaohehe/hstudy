package com.hstudy.app.security

/**
 * 备份信封 v2 用到的密码原语（P0-2）。各平台 actual 必须与 OpenSSL 逐字节一致，
 * known-answer 见 commonTest 的 BackupCryptoKatVectors（由 scripts/gen_backup_crypto_kat.mjs 生成）。
 *
 * 契约：
 * - 密文与 GCM tag 分离返回，绝不拼接，避免跨平台对「最后 16 字节」归属的理解差异。
 * - 解密只在认证通过时返回明文；认证失败、输入长度非法都返回 null，且不得把已解出的字节留在返回值里。
 * - 任何 DEK/口令/恢复码/明文都不允许进入日志、Diagnostics 标签或 Analytics。
 */
internal expect object BackupCryptoPrimitive {
    /** CSPRNG 取 [count] 字节；失败抛 IllegalStateException（属于不可继续的环境故障）。 */
    fun randomBytes(count: Int): ByteArray

    /**
     * PBKDF2-HMAC-SHA256，输出 [outputBytes] 字节。
     *
     * 口令侧统一按 UTF-8 字节参与运算：Android 的 `PBEKeySpec` 会把 char[] 再编码成 UTF-8，
     * iOS 桥走 `dataUsingEncoding:NSUTF8StringEncoding`。若这里收 ByteArray，含 ≥0x80 字节的
     * secret 会在 Android 侧被二次 UTF-8 展开，双端算出不同的 KEK 且只在 CI 才暴露，因此入参定为 String。
     * KAT 向量里的 secret 存的是 OpenSSL 实际喂入的 UTF-8 字节，测试侧用 decodeToString() 还原。
     */
    fun pbkdf2Sha256(secret: String, salt: ByteArray, iterations: Int, outputBytes: Int): ByteArray

    /** AES-256-GCM 加密；key/iv/tag 长度非法或底层失败返回 null。 */
    fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, aad: ByteArray, plaintext: ByteArray): BackupGcmResult?

    /** AES-256-GCM 解密；认证失败返回 null。 */
    fun aesGcmDecrypt(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        ciphertext: ByteArray,
        tag: ByteArray,
    ): ByteArray?
}

/** GCM 输出：密文与认证标签分离，各 16 字节的 tag 由 [BackupCryptoPrimitive] 保证。 */
internal class BackupGcmResult(val ciphertext: ByteArray, val tag: ByteArray)

internal const val BACKUP_AES_KEY_BYTES: Int = 32
internal const val BACKUP_GCM_IV_BYTES: Int = 12
internal const val BACKUP_GCM_TAG_BYTES: Int = 16

/**
 * 共享的参数校验放在 common 侧，双端 actual 只写平台调用，避免 Android 与 iOS 对
 * 「什么算非法输入」产生分歧（这类分歧在 CI 之前无法察觉）。
 */
internal object BackupCrypto {
    fun randomBytes(count: Int): ByteArray {
        require(count > 0) { "randomBytes count must be positive" }
        return BackupCryptoPrimitive.randomBytes(count)
    }

    fun pbkdf2Sha256(secret: String, salt: ByteArray, iterations: Int, outputBytes: Int): ByteArray {
        require(salt.isNotEmpty()) { "pbkdf2 salt must not be empty" }
        require(iterations > 0) { "pbkdf2 iterations must be positive" }
        require(outputBytes in 1..64) { "pbkdf2 outputBytes out of range" }
        return BackupCryptoPrimitive.pbkdf2Sha256(secret, salt, iterations, outputBytes)
    }

    fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, aad: ByteArray, plaintext: ByteArray): BackupGcmResult? {
        if (key.size != BACKUP_AES_KEY_BYTES || iv.size != BACKUP_GCM_IV_BYTES) return null
        return BackupCryptoPrimitive.aesGcmEncrypt(key, iv, aad, plaintext)
    }

    fun aesGcmDecrypt(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        ciphertext: ByteArray,
        tag: ByteArray,
    ): ByteArray? {
        if (key.size != BACKUP_AES_KEY_BYTES || iv.size != BACKUP_GCM_IV_BYTES) return null
        if (tag.size != BACKUP_GCM_TAG_BYTES) return null
        return BackupCryptoPrimitive.aesGcmDecrypt(key, iv, aad, ciphertext, tag)
    }
}
