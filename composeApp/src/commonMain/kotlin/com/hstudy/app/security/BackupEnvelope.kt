package com.hstudy.app.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString

/**
 * 备份信封 v2：随机数据密钥（DEK）+ 两个独立包裹槽（家长密码 / 恢复码）。
 *
 * 为什么这样切：DEK 不从任何口令派生，所以改口令只需重包 DEK、忘口令可走另一槽，
 * 两种情况都不需要重加密整库。DEK 是 64 字节随机值，前 32B 做加密、后 32B 做认证，
 * 两段互不复用（同一密钥既加密又认证是经典事故源）。
 *
 * 每个 wrap 槽用各自的 KEK（`PBKDF2(口令, 槽盐, 槽迭代次数, 64)`，同样切成 enc||mac）
 * 把同一个 DEK 再封一次。AAD 把「这段密文属于哪个槽、用多贵的 KDF」绑进 MAC 输入：
 *
 * - 把 password 槽的 ct/tag 搬到 recovery 槽 → MAC 输入里的 scheme/序号变了 → 校验失败；
 * - 改 `data.iv` → MAC 输入绑了 iv → 校验失败；
 * - 把 `iterations` 从 600000 改成 1 → **KEK 本身变了**（PBKDF2 的输入），因此封包解不开。
 *   注意归因：拦住迭代下调的是 KDF 输入，不是 AAD 里重写了 iterations；AAD 那份只是冗余第二层。
 *
 * 不设 `kid` 指纹字段：任何「不喂口令就能判定口令对错」的数据都是快速口令校验预言机，
 * 那会把 600k 次迭代的意义抹掉。槽位选择由 scheme 名单承担，正确性由 HMAC 承担。
 *
 * 校验顺序（ETM 的安全核心）：`open` **先比 MAC、后解 CTR**。CTR 只是 XOR，
 * 若先解密再验签，认证失败的密文也已被还原成明文留在内存里。
 *
 * 本文件只做编码与密钥调度，不碰 SQLite、不做 schema 校验（那是 `SqliteBackupValidator` 的职责，
 * 由调用方在拿到明文之后执行）。
 */
internal const val BACKUP_ENVELOPE_TYPE = "hstudy_db_backup"
internal const val BACKUP_ENVELOPE_V1_VERSION = 1
internal const val BACKUP_ENVELOPE_V2_VERSION = 2
internal const val BACKUP_CIPHER_CTR_HMAC = "AES-256-CTR+HMAC-SHA256"
internal const val BACKUP_KDF_PBKDF2_SHA256 = "PBKDF2-HMAC-SHA256"

internal const val BACKUP_WRAP_SCHEME_PASSWORD = "password"
internal const val BACKUP_WRAP_SCHEME_RECOVERY = "recovery"

/** 与家长密码哈希同参数：密码槽不额外降低强度。 */
internal const val BACKUP_WRAP_ITERATIONS_PASSWORD = 600_000

/** 恢复码自身 ≥96 bit 熵，100k 已足够，且把导出耗时压到可接受范围。 */
internal const val BACKUP_WRAP_ITERATIONS_RECOVERY = 100_000

/** 12 字节 → base32 20 字符（≥96 bit），够人手抄一次。 */
internal const val BACKUP_RECOVERY_CODE_BYTES = 12

private const val SLOT_SALT_BYTES = 16

@Serializable
internal data class BackupWrapSlot(
    val scheme: String? = null,
    val iterations: Int? = null,
    val salt: String? = null,
    val iv: String? = null,
    val ct: String? = null,
    val tag: String? = null,
)

@Serializable
internal data class BackupEncryptedPayload(
    val iv: String? = null,
    val ct: String? = null,
    val tag: String? = null,
)

@Serializable
internal data class BackupEnvelope(
    val type: String? = null,
    val version: Int? = null,
    val cipher: String? = null,
    val kdf: String? = null,
    val data: BackupEncryptedPayload? = null,
    val wrap: List<BackupWrapSlot> = emptyList(),
)

/** v1 是已发布版本（v3.3.4）写出的明文信封；它的 `data` 是 String，与 v2 形状冲突，必须单独建模。 */
@Serializable
internal data class BackupPlaintextEnvelope(
    val type: String? = null,
    val version: Int? = null,
    val data: String? = null,
)

internal class SealedBackup(val json: String, val recoveryCode: String)

/**
 * 单一结果类型：成功两种（v2 解密 / v1 明文兼容），失败两种（口令不对 / 信封不合法）。
 * 失败措辞刻意合并「口令错」与「内容被篡改」——两者可区分就等于给攻击者一个校验 oracle。
 */
internal sealed class OpenOutcome {
    /** v2 信封解密成功。 */
    data class Encrypted(val dbBytes: ByteArray) : OpenOutcome()

    /**
     * v1 明文信封。按批准的兼容策略仍然放行，但调用方必须提示重新导出，
     * 否则用户会以为自己手上已经是一份「加密备份」。
     */
    data class LegacyPlaintext(val dbBytes: ByteArray) : OpenOutcome()

    /** 口令/恢复码不对，或任何一处认证失败。 */
    object WrongSecret : OpenOutcome()

    /** 不是本 App 的信封、字段缺失、长度非法、版本未知。[reason] 是固定串，绝不回显输入内容。 */
    data class Malformed(val reason: String) : OpenOutcome()

    val dbBytesOrNull: ByteArray?
        get() = when (this) {
            is Encrypted -> dbBytes
            is LegacyPlaintext -> dbBytes
            else -> null
        }
}

internal object BackupEnvelopeCodec {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 加密整库字节。[password] 为空（null/空白）时只生成 recovery 槽——不强迫用户先设家长密码。
     * 恢复码每次新生成；调用方负责只显示一次、不落库、不进日志。
     */
    fun seal(dbBytes: ByteArray, password: String?): SealedBackup {
        val recoveryCode = Base32.encode(BackupCrypto.randomBytes(BACKUP_RECOVERY_CODE_BYTES))
        val dek = BackupCrypto.randomBytes(BACKUP_DEK_BYTES)
        try {
            val slots = buildList {
                if (!password.isNullOrBlank()) {
                    add(wrapDek(dek, size, BACKUP_WRAP_SCHEME_PASSWORD, password, BACKUP_WRAP_ITERATIONS_PASSWORD))
                }
                add(wrapDek(dek, size, BACKUP_WRAP_SCHEME_RECOVERY, recoveryCode, BACKUP_WRAP_ITERATIONS_RECOVERY))
            }
            val dataIvText = BackupCrypto.randomBytes(BACKUP_CTR_IV_BYTES).toBase64()
            val payload = BackupCrypto.seal(
                encKey = dek.copyOfRange(0, BACKUP_AES_KEY_BYTES),
                macKey = dek.copyOfRange(BACKUP_AES_KEY_BYTES, BACKUP_DEK_BYTES),
                iv = dataIvText.decodeBase64CanonicalOrEmpty(),
                aad = dataAad(dataIvText),
                plaintext = dbBytes,
            ) ?: error("ETM seal refused a well-formed request")
            val envelope = BackupEnvelope(
                type = BACKUP_ENVELOPE_TYPE,
                version = BACKUP_ENVELOPE_V2_VERSION,
                cipher = BACKUP_CIPHER_CTR_HMAC,
                kdf = BACKUP_KDF_PBKDF2_SHA256,
                data = BackupEncryptedPayload(dataIvText, payload.ciphertext.toBase64(), payload.tag.toBase64()),
                wrap = slots,
            )
            return SealedBackup(json.encodeToString(BackupEnvelope.serializer(), envelope), recoveryCode)
        } finally {
            // best-effort：GC 前是否留副本无法在 Kotlin 侧保证，但至少不主动把 DEK 留在可复用缓冲里。
            dek.fill(0)
        }
    }

    /**
     * 解出数据库字节。[scheme] 传 null 时按信封槽序逐个尝试；导入 UI 已知用户输入的是哪类口令时
     * 传具体 scheme，省掉一次 600k 迭代。
     */
    fun open(text: String, secret: String?, scheme: String? = null): OpenOutcome {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return OpenOutcome.Malformed("empty")
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return OpenOutcome.Malformed("not-json")

        // v1 先试：它的 data 是 String，v2 文档会在同一个 key 上撞类型，所以两种形状互斥。
        parsePlaintext(trimmed)?.let { legacy ->
            if (legacy.type != BACKUP_ENVELOPE_TYPE || legacy.data == null) return OpenOutcome.Malformed("bad-v1")
            if (legacy.version != BACKUP_ENVELOPE_V1_VERSION) {
                return OpenOutcome.Malformed("unknown-version-${legacy.version}")
            }
            val bytes = legacy.data.decodeBase64Canonical() ?: return OpenOutcome.Malformed("bad-v1-payload")
            return OpenOutcome.LegacyPlaintext(bytes)
        }

        val envelope = parseEnvelope(trimmed) ?: return OpenOutcome.Malformed("not-recognised-envelope")
        if (envelope.type != BACKUP_ENVELOPE_TYPE) return OpenOutcome.Malformed("bad-type")
        if (envelope.version != BACKUP_ENVELOPE_V2_VERSION) {
            return OpenOutcome.Malformed("unknown-version-${envelope.version}")
        }
        if (envelope.cipher != BACKUP_CIPHER_CTR_HMAC || envelope.kdf != BACKUP_KDF_PBKDF2_SHA256) {
            return OpenOutcome.Malformed("unsupported-algorithm")
        }
        val payload = envelope.data ?: return OpenOutcome.Malformed("missing-data")
        val dataIvText = payload.iv ?: return OpenOutcome.Malformed("missing-data-iv")
        val dataIv = dataIvText.decodeBase64Canonical()?.takeIf { it.size == BACKUP_CTR_IV_BYTES }
            ?: return OpenOutcome.Malformed("bad-data-iv")
        val dataCipher = payload.ct?.decodeBase64Canonical() ?: return OpenOutcome.Malformed("bad-data-ct")
        val dataTag = payload.tag?.decodeBase64Canonical()?.takeIf { it.size == BACKUP_HMAC_TAG_BYTES }
            ?: return OpenOutcome.Malformed("bad-data-tag")
        if (envelope.wrap.isEmpty()) return OpenOutcome.Malformed("no-wrap-slots")
        if (secret.isNullOrBlank()) return OpenOutcome.WrongSecret

        for ((index, slot) in envelope.wrap.withIndex()) {
            if (scheme != null && slot.scheme != scheme) continue
            val dek = unwrapDek(slot, index, secret) ?: continue
            val plaintext = try {
                BackupCrypto.open(
                    encKey = dek.copyOfRange(0, BACKUP_AES_KEY_BYTES),
                    macKey = dek.copyOfRange(BACKUP_AES_KEY_BYTES, BACKUP_DEK_BYTES),
                    iv = dataIv,
                    aad = dataAad(dataIvText),
                    ciphertext = dataCipher,
                    tag = dataTag,
                )
            } finally {
                dek.fill(0)
            } ?: continue
            return OpenOutcome.Encrypted(plaintext)
        }
        return OpenOutcome.WrongSecret
    }

    /** 供 UI 决定「该问什么」：只读头部，不做任何口令运算。 */
    fun availableSchemes(text: String): List<String> =
        parseEnvelope(text.trim())?.wrap?.mapNotNull { it.scheme } ?: emptyList()

    private fun wrapDek(dek: ByteArray, index: Int, scheme: String, secret: String, iterations: Int): BackupWrapSlot {
        val saltText = BackupCrypto.randomBytes(SLOT_SALT_BYTES).toBase64()
        val ivText = BackupCrypto.randomBytes(BACKUP_CTR_IV_BYTES).toBase64()
        val kek = BackupCrypto.pbkdf2Sha256(
            secret = secret,
            salt = saltText.decodeBase64CanonicalOrEmpty(),
            iterations = iterations,
            outputBytes = BACKUP_DERIVED_BYTES,
        )
        val wrapped = try {
            BackupCrypto.seal(
                encKey = kek.copyOfRange(0, BACKUP_AES_KEY_BYTES),
                macKey = kek.copyOfRange(BACKUP_AES_KEY_BYTES, BACKUP_DERIVED_BYTES),
                iv = ivText.decodeBase64CanonicalOrEmpty(),
                aad = wrapAad(index, scheme, iterations, saltText, ivText),
                plaintext = dek,
            ) ?: error("ETM wrap refused a well-formed request")
        } finally {
            kek.fill(0)
        }
        return BackupWrapSlot(
            scheme = scheme,
            iterations = iterations,
            salt = saltText,
            iv = ivText,
            ct = wrapped.ciphertext.toBase64(),
            tag = wrapped.tag.toBase64(),
        )
    }

    private fun unwrapDek(slot: BackupWrapSlot, index: Int, secret: String): ByteArray? {
        val iterations = slot.iterations ?: return null
        val scheme = slot.scheme ?: return null
        val saltText = slot.salt ?: return null
        val ivText = slot.iv ?: return null
        val ctText = slot.ct ?: return null
        val tagText = slot.tag ?: return null
        val salt = saltText.decodeBase64Canonical()?.takeIf { it.size == SLOT_SALT_BYTES } ?: return null
        val iv = ivText.decodeBase64Canonical()?.takeIf { it.size == BACKUP_CTR_IV_BYTES } ?: return null
        val ct = ctText.decodeBase64Canonical()?.takeIf { it.size == BACKUP_DEK_BYTES } ?: return null
        val tag = tagText.decodeBase64Canonical()?.takeIf { it.size == BACKUP_HMAC_TAG_BYTES } ?: return null
        val canonicalSecret = when (scheme) {
            // 恢复码是给人抄写的，大小写/空格/分组横线都不该改变 KEK；这里强制还原成生成时的拼写。
            BACKUP_WRAP_SCHEME_RECOVERY -> Base32.decode(Base32.normalize(secret))
                ?.takeIf { it.size == BACKUP_RECOVERY_CODE_BYTES }
                ?.let { Base32.encode(it) }
                ?: return null
            // 家长密码原样参与：大小写与空格是凭据本身的一部分，归一化等于削弱口令。
            else -> secret
        }
        val kek = runCatching {
            BackupCrypto.pbkdf2Sha256(canonicalSecret, salt, iterations, BACKUP_DERIVED_BYTES)
        }.getOrNull() ?: return null
        return try {
            BackupCrypto.open(
                encKey = kek.copyOfRange(0, BACKUP_AES_KEY_BYTES),
                macKey = kek.copyOfRange(BACKUP_AES_KEY_BYTES, BACKUP_DERIVED_BYTES),
                iv = iv,
                aad = wrapAad(index, scheme, iterations, saltText, ivText),
                ciphertext = ct,
                tag = tag,
            )?.takeIf { it.size == BACKUP_DEK_BYTES }
        } finally {
            kek.fill(0)
        }
    }

    private fun wrapAad(index: Int, scheme: String, iterations: Int, salt: String, iv: String): ByteArray =
        "hstudy-backup:v2:wrap:$index:$scheme:$iterations:$salt:$iv".encodeToByteArray()

    private fun dataAad(dataIvText: String): ByteArray =
        "hstudy-backup:v2:data:$dataIvText".encodeToByteArray()

    private fun parseEnvelope(text: String): BackupEnvelope? = runCatching {
        json.decodeFromString(BackupEnvelope.serializer(), text)
    }.getOrNull()

    private fun parsePlaintext(text: String): BackupPlaintextEnvelope? = runCatching {
        json.decodeFromString(BackupPlaintextEnvelope.serializer(), text)
    }.getOrNull()
}

private fun ByteArray.toBase64(): String = toByteString().base64()

/**
 * 严格 base64：宽松解码会接受漏填充等非规范写法，这里要求逐字节回环相等。
 * 与 `ParentPasswordHasher.android.kt` 里 `decodeBase64` 的口径一致——落盘格式必须唯一。
 */
private fun String.decodeBase64Canonical(): ByteArray? =
    decodeBase64()?.toByteArray()?.takeIf { it.toBase64() == this }

/** 仅用于本文件内部自己生成的、必定合法的串。 */
private fun String.decodeBase64CanonicalOrEmpty(): ByteArray = decodeBase64Canonical() ?: ByteArray(0)
