package com.hstudy.app.security

/**
 * 备份信封的密码原语（P0-2）。
 *
 * 分工是刻意设计的结果，不是随手拆分：
 * - **平台只提供两个最朴素、语义无歧义的公共调用**：单块 AES-256 分组运算与 HMAC-SHA256。
 *   前一轮把 CTR/GCM 的组装也交给平台（CommonCrypto 的 `CCCryptorCreateWithMode` 流式 AEAD），
 *   结果 iOS 上「调用成功但结果与 OpenSSL 不一致」（handoff §46）——那些约定（tag 从
 *   `CCCryptorFinal` 取、AAD 用 `CCCryptorUpdate(..., NULL, 0, &used)` 喂、mode 枚举是否在公共头里）
 *   我在 Windows 上一律无法本地证伪，只能一轮轮烧 macOS 容量去猜。
 * - **计数器模式与 ETM 组装放在 common Kotlin**：纯代码、双端同一份、可用 OpenSSL 生成的
 *   known-answer 向量在 JVM 上先证死，再让 CI 只在 iOS 上确认「同一份 Kotlin + 两个公共调用」的等值。
 *
 * ECB 在此**只当块伪随机函数**使用（CTR 的定义式 keystream_i = E(K, counter_i)）。
 * 任何业务数据都不会用 ECB 直接加密；数据加密一律走 CTR + HMAC 的 encrypt-then-MAC。
 *
 * 契约：
 * - 入参长度非法一律返回 null，不在双端各自解释「什么叫非法」。
 * - 任何 DEK/口令/恢复码/明文都不允许进入日志、Diagnostics 标签或 Analytics。
 *
 * known-answer 见 commonTest 的 BackupCryptoKatVectors（由 scripts/gen_backup_crypto_kat.mjs 生成，
 * 其 ECB 首例锚定 NIST SP 800-38D §C.3 Case 14 的发布值）。
 */
internal expect object BackupCryptoPrimitive {
    /** CSPRNG 取 [count] 字节；失败抛 IllegalStateException（属于不可继续的环境故障）。 */
    fun randomBytes(count: Int): ByteArray

    /**
     * PBKDF2-HMAC-SHA256，输出 [outputBytes] 字节（≤64，多段密钥直接切分取用）。
     *
     * 口令侧统一按 UTF-8 字节参与运算：Android 的 `PBEKeySpec` 会把 char[] 再编码成 UTF-8，
     * iOS 桥由 Kotlin 先 `encodeToByteArray()` 再喂字节。若入参定为 ByteArray，含 ≥0x80 字节的
     * secret 会在 Android 侧被二次 UTF-8 展开，双端算出不同 KEK 且只在 CI 才暴露，因此定为 String。
     * 向量里的 secret 存的是 OpenSSL 实际喂入的 UTF-8 字节，测试侧用 decodeToString() 还原。
     */
    fun pbkdf2Sha256(secret: String, salt: ByteArray, iterations: Int, outputBytes: Int): ByteArray

    /** 单块 AES-256 加密。key 必须 32B、block 必须 16B，否则返回 null。 */
    fun aesBlockEncrypt(key: ByteArray, block: ByteArray): ByteArray?

    /** HMAC-SHA256，输出 32B。底层失败返回 null（key 长度本身可以任意）。 */
    fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray?
}

internal const val BACKUP_AES_KEY_BYTES: Int = 32
internal const val BACKUP_CTR_IV_BYTES: Int = 16
internal const val BACKUP_AES_BLOCK_BYTES: Int = 16
internal const val BACKUP_HMAC_TAG_BYTES: Int = 32

/** DEK = 加密密钥 32B + 认证密钥 32B，随机一次生成、两段互不复用。 */
internal const val BACKUP_DEK_BYTES: Int = BACKUP_AES_KEY_BYTES * 2

/** PBKDF2 一次派生出 enc||mac 两段。 */
internal const val BACKUP_DERIVED_BYTES: Int = BACKUP_DEK_BYTES

/**
 * AES-256-CTR（在 common 侧由单块 ECB 组装）。
 *
 * 计数器约定：`iv` 就是首个 16 字节计数器块，按**大端无符号整数**逐块 +1。
 * 这条约定不是随手定的：生成器用同一套 JS 逻辑与 Node 原生 `aes-256-ctr` 逐字节对撞过
 * （含计数器接近回退进位的边界用例），所以它与 OpenSSL 一致。
 */
internal fun backupAesCtrXor(key: ByteArray, iv: ByteArray, data: ByteArray): ByteArray? {
    if (key.size != BACKUP_AES_KEY_BYTES) return null
    if (iv.size != BACKUP_CTR_IV_BYTES) return null
    val out = ByteArray(data.size)
    val counter = iv.copyOf()
    var offset = 0
    while (offset < data.size) {
        val keystream = BackupCryptoPrimitive.aesBlockEncrypt(key, counter) ?: return null
        val take = minOf(BACKUP_AES_BLOCK_BYTES, data.size - offset)
        for (index in 0 until take) {
            out[offset + index] = (data[offset + index].toInt() xor keystream[index].toInt()).toByte()
        }
        offset += take
        var byte = BACKUP_CTR_IV_BYTES - 1
        while (byte >= 0) {
            counter[byte] = (counter[byte].toInt() + 1).toByte()
            if (counter[byte].toInt() != 0) break
            byte--
        }
    }
    return out
}

/**
 * 恒定时间比较。commonMain 没有 `@Synchronized`/JVM MessageDigest.isEqual，
 * 手写循环即可，但要保证不提前返回（短路会把差异位置泄露成时序差）。
 */
internal fun backupConstantTimeEquals(left: ByteArray, right: ByteArray): Boolean {
    if (left.size != right.size) return false
    var difference = 0
    for (index in left.indices) {
        difference = difference or (left[index].toInt() xor right[index].toInt())
    }
    return difference == 0
}

/**
 * ETM 的 MAC 输入构造：`encKey || iv || be32(aad.size) || aad || be32(ct.size) || ct`。
 *
 * 绑 iv：换 IV 必须重算 MAC。
 * 写两个长度前缀：让 aad/ct 的边界唯一（否则空 AAD + 4 字节明文与其它切法可能拼出同一段字节）。
 * 绑 encKey：纯 ETM 只认证密文，不认证「用哪把密钥解」。若 encKey 与 macKey 被拆开来传，
 * 验签会通过而 CTR 解出垃圾明文，错误会一路漂到 SQLite 校验器才炸，现场毫无信息量。
 * 两半同源于 DEK，所以这不增加攻击面，只把「任何密钥不匹配」统一收敛成 null。
 */
internal fun backupEtmMacInput(
    encKey: ByteArray,
    iv: ByteArray,
    aad: ByteArray,
    ciphertext: ByteArray,
): ByteArray {
    val total = encKey.size + iv.size + 4 + aad.size + 4 + ciphertext.size
    val input = ByteArray(total)
    var at = 0
    encKey.copyInto(input, at); at += encKey.size
    iv.copyInto(input, at); at += iv.size
    writeBigEndian32(input, at, aad.size); at += 4
    aad.copyInto(input, at); at += aad.size
    writeBigEndian32(input, at, ciphertext.size); at += 4
    ciphertext.copyInto(input, at)
    return input
}

private fun writeBigEndian32(target: ByteArray, at: Int, value: Int) {
    val unsigned = value.toLong() and 0xffffffffL
    target[at] = ((unsigned shr 24) and 0xff).toByte()
    target[at + 1] = ((unsigned shr 16) and 0xff).toByte()
    target[at + 2] = ((unsigned shr 8) and 0xff).toByte()
    target[at + 3] = (unsigned and 0xff).toByte()
}

internal class BackupEtmResult(val ciphertext: ByteArray, val tag: ByteArray)

/**
 * AES-256-CTR + HMAC-SHA256 的 encrypt-then-MAC。
 *
 * 校验顺序是这条构造的安全核心：`open` **先验 tag、后解 CTR**。CTR 只是 XOR，
 * 一旦先解密再验签，MAC 不匹配的密文也已经被还原成明文留在内存里，等于把
 * ETM 写成了最危险的「先解密」形态。
 */
internal object BackupEtm {
    fun seal(encKey: ByteArray, macKey: ByteArray, iv: ByteArray, aad: ByteArray, plaintext: ByteArray): BackupEtmResult? {
        if (iv.size != BACKUP_CTR_IV_BYTES) return null
        val ciphertext = backupAesCtrXor(encKey, iv, plaintext) ?: return null
        val tag = BackupCryptoPrimitive.hmacSha256(macKey, backupEtmMacInput(encKey, iv, aad, ciphertext)) ?: return null
        if (tag.size != BACKUP_HMAC_TAG_BYTES) return null
        return BackupEtmResult(ciphertext, tag)
    }

    fun open(encKey: ByteArray, macKey: ByteArray, iv: ByteArray, aad: ByteArray, ciphertext: ByteArray, tag: ByteArray): ByteArray? {
        if (iv.size != BACKUP_CTR_IV_BYTES) return null
        if (tag.size != BACKUP_HMAC_TAG_BYTES) return null
        val expected = BackupCryptoPrimitive.hmacSha256(macKey, backupEtmMacInput(encKey, iv, aad, ciphertext)) ?: return null
        if (!backupConstantTimeEquals(expected, tag)) return null   // 验不过就绝不解密
        return backupAesCtrXor(encKey, iv, ciphertext)
    }
}

/**
 * 共享的参数校验放在 common 侧，双端 actual 只写平台调用。
 */
internal object BackupCrypto {
    fun randomBytes(count: Int): ByteArray {
        require(count > 0) { "randomBytes count must be positive" }
        return BackupCryptoPrimitive.randomBytes(count)
    }

    fun pbkdf2Sha256(secret: String, salt: ByteArray, iterations: Int, outputBytes: Int): ByteArray {
        require(salt.isNotEmpty()) { "pbkdf2 salt must not be empty" }
        require(iterations > 0) { "pbkdf2 iterations must be positive" }
        require(outputBytes in 1..BACKUP_DERIVED_BYTES) { "pbkdf2 outputBytes out of range" }
        return BackupCryptoPrimitive.pbkdf2Sha256(secret, salt, iterations, outputBytes)
    }

    /** 加密 `plaintext` 并返回密文与 32B HMAC tag（ETM 顺序由 [BackupEtm] 保证）。 */
    fun seal(encKey: ByteArray, macKey: ByteArray, iv: ByteArray, aad: ByteArray, plaintext: ByteArray): BackupEtmResult? {
        if (encKey.size != BACKUP_AES_KEY_BYTES || macKey.size != BACKUP_AES_KEY_BYTES) return null
        return BackupEtm.seal(encKey, macKey, iv, aad, plaintext)
    }

    fun open(
        encKey: ByteArray,
        macKey: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        ciphertext: ByteArray,
        tag: ByteArray,
    ): ByteArray? {
        if (encKey.size != BACKUP_AES_KEY_BYTES || macKey.size != BACKUP_AES_KEY_BYTES) return null
        return BackupEtm.open(encKey, macKey, iv, aad, ciphertext, tag)
    }
}
