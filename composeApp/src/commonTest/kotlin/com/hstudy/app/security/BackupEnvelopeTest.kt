package com.hstudy.app.security

import kotlinx.serialization.json.Json
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * 备份信封 v2 的契约测试（P0-2 Step 2）。
 *
 * 密码原语本身由 `BackupCryptoTest` 的 OpenSSL known-answer 向量守着；这里守的是密钥调度与绑定：
 * 槽位不可互换、KDF 成本不可下调、明文与口令不得出现在信封文本里。这几条写错的后果是
 * 「用户备份永久解不开」或「备份可被伪造」，而普通功能测试仍然全绿。
 *
 * PBKDF2 是 600k/100k 次迭代，所以整份测试只 seal 两次，篡改用例都在同一份 JSON 上做字符串手术。
 */
class BackupEnvelopeTest {
    private val json = Json { ignoreUnknownKeys = true }

    /** 带真实 SQLite 头，好让「明文不得出现在信封里」这条断言有意义。 */
    private val dbFixture: ByteArray =
        ("SQLite format 3\u0000" + "task 标题 小明今天的错题：分数加法 \u0001\u0002").encodeToByteArray() +
            ByteArray(64) { (it % 251).toByte() }

    private val password = "家长密码-Pw-123"

    private val sealedWithPassword: SealedBackup by lazy {
        BackupEnvelopeCodec.seal(dbFixture, password)
    }

    private val sealedWithoutPassword: SealedBackup by lazy {
        BackupEnvelopeCodec.seal(dbFixture, null)
    }

    private fun decode(text: String): BackupEnvelope =
        json.decodeFromString(BackupEnvelope.serializer(), text)

    private fun encode(envelope: BackupEnvelope): String =
        json.encodeToString(BackupEnvelope.serializer(), envelope)

    // --- 基本往返 ---

    @Test
    fun sealThenOpenWithPasswordRoundTrips() {
        val outcome = BackupEnvelopeCodec.open(sealedWithPassword.json, password)
        val opened = assertIs<OpenOutcome.Encrypted>(outcome)
        assertContentEquals(dbFixture, opened.dbBytes)
    }

    @Test
    fun sealThenOpenWithRecoveryCodeRoundTrips() {
        val outcome = BackupEnvelopeCodec.open(sealedWithPassword.json, sealedWithPassword.recoveryCode)
        val opened = assertIs<OpenOutcome.Encrypted>(outcome)
        assertContentEquals(dbFixture, opened.dbBytes)
    }

    @Test
    fun missingParentPasswordStillProducesAnOpenableRecoverySlot() {
        assertEquals(listOf(BACKUP_WRAP_SCHEME_RECOVERY), BackupEnvelopeCodec.availableSchemes(sealedWithoutPassword.json))
        val outcome = BackupEnvelopeCodec.open(sealedWithoutPassword.json, sealedWithoutPassword.recoveryCode)
        val opened = assertIs<OpenOutcome.Encrypted>(outcome)
        assertContentEquals(dbFixture, opened.dbBytes)
    }

    @Test
    fun recoveryCodeIsTwentyBase32CharsDecodingToTwelveBytes() {
        val code = sealedWithPassword.recoveryCode
        assertEquals(20, code.length, "恢复码按 5 字符分组共 4 组")
        val raw = Base32.decode(code)
        assertTrue(raw != null && raw.size == BACKUP_RECOVERY_CODE_BYTES, "恢复码必须是规范 base32")
    }

    @Test
    fun typedRecoveryCodeSurvivesCaseSpaceAndDashNoise() {
        // 用户从纸上抄：大小写、空格、分组横线都不该让备份解不开。
        val code = sealedWithPassword.recoveryCode
        val noisy = code.lowercase().chunked(5).joinToString("-")
        val outcome = BackupEnvelopeCodec.open(sealedWithPassword.json, noisy)
        val opened = assertIs<OpenOutcome.Encrypted>(outcome)
        assertContentEquals(dbFixture, opened.dbBytes)
    }

    @Test
    fun schemeHintSelectsOnlyTheMatchingSlot() {
        val wrongSlotHint = BackupEnvelopeCodec.open(
            sealedWithPassword.json,
            sealedWithPassword.recoveryCode,
            scheme = BACKUP_WRAP_SCHEME_PASSWORD,
        )
        assertIs<OpenOutcome.WrongSecret>(wrongSlotHint, "hint 指定 password 时不该去试 recovery 的输入")
    }

    // --- 认证失败与防篡改 ---

    @Test
    fun wrongSecretIsRejectedAndIndistinguishableFromTampering() {
        assertIs<OpenOutcome.WrongSecret>(BackupEnvelopeCodec.open(sealedWithPassword.json, "猜的"))
        assertIs<OpenOutcome.WrongSecret>(BackupEnvelopeCodec.open(sealedWithPassword.json, ""))
        assertIs<OpenOutcome.WrongSecret>(BackupEnvelopeCodec.open(sealedWithPassword.json, null))

        val flipped = sealedWithPassword.json.replaceTagFlip()
        assertIs<OpenOutcome.WrongSecret>(BackupEnvelopeCodec.open(flipped, password))
    }

    @Test
    fun flippingOneDataCipherBitBreaksAuthentication() {
        val envelope = decode(sealedWithPassword.json)
        val ct = envelope.data!!.ct!!
        val raw = decodeBase64(ct)
        raw[0] = (raw[0].toInt() xor 0x01).toByte()
        val tampered = envelope.copy(data = envelope.data!!.copy(ct = encodeBase64(raw)))
        assertIs<OpenOutcome.WrongSecret>(BackupEnvelopeCodec.open(encode(tampered), password))
    }

    @Test
    fun swappingWrapSlotsIsRejectedByAadBinding() {
        // 两个槽整体对调：各自的 ct/tag 不变，但序号与 scheme 不再与 AAD 一致。
        val envelope = decode(sealedWithPassword.json)
        assertEquals(2, envelope.wrap.size)
        val swapped = envelope.copy(wrap = envelope.wrap.reversed())
        assertIs<OpenOutcome.WrongSecret>(BackupEnvelopeCodec.open(encode(swapped), password))
        assertIs<OpenOutcome.WrongSecret>(BackupEnvelopeCodec.open(encode(swapped), sealedWithPassword.recoveryCode))
    }

    @Test
    fun loweringIterationsCannotSilentlyCheapenBruteForce() {
        val envelope = decode(sealedWithPassword.json)
        val downgraded = envelope.copy(wrap = envelope.wrap.map { it.copy(iterations = 1) })
        assertIs<OpenOutcome.WrongSecret>(BackupEnvelopeCodec.open(encode(downgraded), password))
        assertIs<OpenOutcome.WrongSecret>(
            BackupEnvelopeCodec.open(encode(downgraded), sealedWithPassword.recoveryCode),
        )
    }

    @Test
    fun changingDataIvBreaksTheDataAadBinding() {
        val envelope = decode(sealedWithPassword.json)
        val altIv = ByteArray(BACKUP_CTR_IV_BYTES) { (it + 7).toByte() }
        val moved = envelope.copy(data = envelope.data!!.copy(iv = encodeBase64(altIv)))
        assertIs<OpenOutcome.WrongSecret>(BackupEnvelopeCodec.open(encode(moved), password))
    }

    @Test
    fun parentPasswordIsNeverCaseOrSpaceNormalized() {
        // 归一化只适用于恢复码。把口令的大小写或空格折叠掉，等于悄悄削弱用户凭据的强度。
        val mixedCase = "Pass Word-1"
        val sealed = BackupEnvelopeCodec.seal(dbFixture, mixedCase)
        assertIs<OpenOutcome.Encrypted>(
            BackupEnvelopeCodec.open(sealed.json, mixedCase, BACKUP_WRAP_SCHEME_PASSWORD),
        )
        assertIs<OpenOutcome.WrongSecret>(
            BackupEnvelopeCodec.open(sealed.json, mixedCase.lowercase(), BACKUP_WRAP_SCHEME_PASSWORD),
        )
        assertIs<OpenOutcome.WrongSecret>(
            BackupEnvelopeCodec.open(sealed.json, "$mixedCase ", BACKUP_WRAP_SCHEME_PASSWORD),
        )
    }

    // --- 版本与形状 ---

    @Test
    fun legacyV1PlaintextEnvelopeStillOpensButIsFlagged() {
        val legacy = """{"type":"hstudy_db_backup","version":1,"data":"${encodeBase64(dbFixture)}"}"""
        val outcome = BackupEnvelopeCodec.open(legacy, password)
        val openedLegacy = assertIs<OpenOutcome.LegacyPlaintext>(outcome)
        assertContentEquals(dbFixture, openedLegacy.dbBytes)
    }

    @Test
    fun unknownVersionsAndForeignFilesAreMalformed() {
        val future = decode(sealedWithPassword.json).copy(version = 3)
        val reason = BackupEnvelopeCodec.open(encode(future), password)
        val malformed = assertIs<OpenOutcome.Malformed>(reason)
        assertEquals("unknown-version-3", malformed.reason)

        assertIs<OpenOutcome.Malformed>(BackupEnvelopeCodec.open("not json at all", password))
        assertIs<OpenOutcome.Malformed>(BackupEnvelopeCodec.open("", password))
        assertIs<OpenOutcome.Malformed>(BackupEnvelopeCodec.open("""{"type":"other","version":1,"data":"AA=="}""", password))
    }

    @Test
    fun nonCanonicalBase64InV1IsRejected() {
        // 宽松解码会接受漏填充；落盘格式必须逐字节回环，否则同一份数据能有多种写法。
        val canonical = encodeBase64(dbFixture)
        val sloppy = canonical.trimEnd('=')
        assertIs<OpenOutcome.Malformed>(
            BackupEnvelopeCodec.open("""{"type":"hstudy_db_backup","version":1,"data":"$sloppy"}""", password),
        )
    }

    // --- 泄露面 ---

    @Test
    fun envelopeTextCarriesNoPlaintextNoKeyMaterialAndNoSecrets() {
        val text = sealedWithPassword.json
        assertTrue(text.indexOf("SQLite") < 0, "信封不得含数据库明文头")
        assertTrue(!text.contains(password), "信封不得含家长密码")
        assertTrue(!text.contains(sealedWithPassword.recoveryCode), "信封不得含恢复码")
        // CTR 是流式密文：数据密文长度必须恰等于明文长度。多出来的 32 字节意味着有人把 tag
        // 拼进了 ct，那会同时破坏跨平台契约（tag 本应独立成字段）。
        assertEquals(
            dbFixture.size,
            decodeBase64(decode(text).data!!.ct!!).size,
            "数据密文长度必须等于明文长度，tag 不得拼接进 ct",
        )
        // 两个槽用了不同的 iv 与 KEK，iv 与 ct 都不得相同（CTR 下同一密钥复用 iv 会让两段明文
        // 的异或直接泄露，这是 keystream reuse 的致命错误）。
        val slots = decode(text).wrap
        assertEquals(2, slots.size)
        assertTrue(slots[0].iv != slots[1].iv, "槽之间不得复用 iv")
        assertTrue(slots[0].ct != slots[1].ct, "槽之间不得产出相同密文")
        slots.forEach { assertEquals(BACKUP_DEK_BYTES, decodeBase64(it.ct!!).size, "槽密文应正好包住 64B DEK") }
    }

    @Test
    fun failureOutcomesExposeNoBytes() {
        val outcome = BackupEnvelopeCodec.open(sealedWithPassword.json, "猜的")
        assertNullBytes(outcome.dbBytesOrNull)
        val malformed = BackupEnvelopeCodec.open("{bad", password)
        assertNullBytes(malformed.dbBytesOrNull)
    }

    private fun assertNullBytes(bytes: ByteArray?) {
        assertTrue(bytes == null, "失败路径不得交出任何字节")
    }

    private fun String.replaceTagFlip(): String {
        val envelope = decode(this)
        val tag = decodeBase64(envelope.data!!.tag!!)
        tag[tag.size - 1] = (tag[tag.size - 1].toInt() xor 0x01).toByte()
        return encode(envelope.copy(data = envelope.data!!.copy(tag = encodeBase64(tag))))
    }

    private fun decodeBase64(text: String): ByteArray = checkNotNull(text.decodeBase64()).toByteArray()

    /** 与被测代码同一口径（okio），否则 v1 兼容性测的是两种 base64 方言。 */
    private fun encodeBase64(bytes: ByteArray): String = bytes.toByteString().base64()
}
