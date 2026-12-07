package com.hstudy.app.security

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * P0-2：密码原语的 known-answer 与负例。
 *
 * 向量由 scripts/gen_backup_crypto_kat.mjs 从 Node/OpenSSL 生成。三条独立背书：
 * ECB 首例由已验证的 NIST SP 800-38D C.3 Case 14 反推；CTR 由脚本自己从 ECB 拼出的计数器
 * 与 Node 原生 aes-256-ctr 对撞过；HMAC 与 PBKDF2 的 c=1 定义式互校。base32 对齐 RFC 4648 §10。
 *
 * commonTest 会被每个 target 编译并执行，所以同一批断言既是 Android 的实测，
 * 也是 CI iOS 腿对 CommonCrypto 桥的证伪工具（上一轮的 GCM 就是这样被抓出来的）。
 */
class BackupCryptoTest {
    /** 由 CTR 向量派生一条确定性的 MAC 密钥，避免在测试里写死额外常量。 */
    private fun etmKeys(vector: CtrKatVector): Pair<ByteArray, ByteArray> {
        val macKey = assertNotNull(BackupCryptoPrimitive.hmacSha256(vector.key, "etm-mac".encodeToByteArray()))
        return vector.key to macKey
    }

    // --- ECB：只作为块伪随机函数 ---

    @Test
    fun aesBlockMatchesOpenSslVectors() {
        assertTrue(BackupCryptoKatVectors.ecb.isNotEmpty())
        for (vector in BackupCryptoKatVectors.ecb) {
            val out = BackupCryptoPrimitive.aesBlockEncrypt(vector.key, vector.block)
            assertNotNull(out, "${vector.id}: block encrypt returned null")
            assertContentEquals(vector.expected, out, "${vector.id}: block output")
            assertEquals(BACKUP_AES_BLOCK_BYTES, out.size, "${vector.id}: block length")
        }
    }

    @Test
    fun nistDerivedEcbAnchorIsCovered() {
        // 这条断言的意义：新原语挂在 NIST 发布值上，而不是挂在任何人的记忆里。
        val anchor = BackupCryptoKatVectors.ecb.first { it.id == "nist_derived_zero_key_counter2" }
        assertContentEquals(
            byteArrayOf(
                0xce.toByte(), 0xa7.toByte(), 0x40.toByte(), 0x3d,
                0x4d, 0x60, 0x6b, 0x6e,
                0x07, 0x4e, 0xc5.toByte(), 0xd3.toByte(),
                0xba.toByte(), 0xf3.toByte(), 0x9d.toByte(), 0x18,
            ),
            anchor.expected,
            "ECB(0^256, 0^96||00000002) 必须等于 NIST GCM Case 14 的发布密文",
        )
    }

    @Test
    fun aesBlockIsDeterministicBecauseItIsOnlyAPrf() {
        // 同一块必然得到同一输出——这正是「ECB 不能直接加密数据」的原因，
        // 也是它能当 CTR 密钥流发生器的原因。留这条断言是为了防止有人误把本函数当加密用。
        val vector = BackupCryptoKatVectors.ecb.first { it.id == "alt_key_pattern_block" }
        val first = assertNotNull(BackupCryptoPrimitive.aesBlockEncrypt(vector.key, vector.block))
        val second = assertNotNull(BackupCryptoPrimitive.aesBlockEncrypt(vector.key, vector.block))
        assertContentEquals(first, second)
    }

    // --- CTR ---

    @Test
    fun ctrMatchesOpenSslVectors() {
        assertTrue(BackupCryptoKatVectors.ctr.isNotEmpty())
        for (vector in BackupCryptoKatVectors.ctr) {
            val out = backupAesCtrXor(vector.key, vector.iv, vector.data)
            assertNotNull(out, "${vector.id}: ctr returned null")
            assertContentEquals(vector.ciphertext, out, "${vector.id}: ctr output")
            assertEquals(vector.data.size, out.size, "${vector.id}: ctr is length-preserving")
        }
    }

    @Test
    fun ctrIsItsOwnInverse() {
        for (vector in BackupCryptoKatVectors.ctr) {
            val back = backupAesCtrXor(vector.key, vector.iv, vector.ciphertext)
            assertContentEquals(vector.data, back, "${vector.id}: CTR(CTR(pt)) must be pt")
        }
    }

    @Test
    fun ctrCounterOverflowCarriesAcrossBlocks() {
        // 计数器接近 2^128 边界：起始块 +1 后必须整体进位，否则第二块会复用第一块密钥流。
        val key = ByteArray(BACKUP_AES_KEY_BYTES) { 0x11.toByte() }
        val iv = ByteArray(BACKUP_CTR_IV_BYTES) { 0xff.toByte() }   // 全 F：下一个块应回绕到全 0
        val two = ByteArray(32) { (it + 1).toByte() }
        val ct = assertNotNull(backupAesCtrXor(key, iv, two))
        // 手工按定义重算：ks0 = E(k, F^16), ks1 = E(k, 0^16)
        val ks0 = assertNotNull(BackupCryptoPrimitive.aesBlockEncrypt(key, ByteArray(16) { 0xff.toByte() }))
        val ks1 = assertNotNull(BackupCryptoPrimitive.aesBlockEncrypt(key, ByteArray(16)))
        val expected = ByteArray(32) { (two[it].toInt() xor (if (it < 16) ks0[it] else ks1[it - 16]).toInt()).toByte() }
        assertContentEquals(expected, ct, "counter must wrap big-endian across the block boundary")
    }

    // --- HMAC ---

    @Test
    fun hmacMatchesOpenSslVectors() {
        assertTrue(BackupCryptoKatVectors.hmac.isNotEmpty())
        for (vector in BackupCryptoKatVectors.hmac) {
            val tag = BackupCryptoPrimitive.hmacSha256(vector.key, vector.data)
            assertNotNull(tag, "${vector.id}: hmac returned null")
            assertContentEquals(vector.tag, tag, "${vector.id}: hmac output")
            assertEquals(BACKUP_HMAC_TAG_BYTES, tag.size, "${vector.id}: tag is 32B")
        }
    }

    @Test
    fun hmacDependsOnKeyAndData() {
        val vector = BackupCryptoKatVectors.hmac.first { it.key.size == BACKUP_AES_KEY_BYTES && it.data.isNotEmpty() }
        val base = assertNotNull(BackupCryptoPrimitive.hmacSha256(vector.key, vector.data))
        val otherKey = assertNotNull(
            BackupCryptoPrimitive.hmacSha256(vector.key.copyOf().also { it[0] = (it[0].toInt() + 1).toByte() }, vector.data),
        )
        val otherData = assertNotNull(BackupCryptoPrimitive.hmacSha256(vector.key, vector.data.copyOf().also { it[0] = (it[0].toInt() + 1).toByte() }))
        assertTrue(!base.contentEquals(otherKey), "HMAC must depend on the key")
        assertTrue(!base.contentEquals(otherData), "HMAC must depend on the data")
    }

    // --- PBKDF2 / Base32（iOS 上已全绿，保持同源）---

    @Test
    fun pbkdf2MatchesOpenSslVectors() {
        assertTrue(BackupCryptoKatVectors.pbkdf2.isNotEmpty())
        for (vector in BackupCryptoKatVectors.pbkdf2) {
            // secret 存的是 OpenSSL 实际喂入的 UTF-8 字节；KDF 入参按契约还原成 String。
            val derived = BackupCrypto.pbkdf2Sha256(
                secret = vector.secret.decodeToString(),
                salt = vector.salt,
                iterations = vector.iterations,
                outputBytes = vector.outputBytes,
            )
            assertContentEquals(vector.expected, derived, "${vector.id}: derived key")
            assertEquals(vector.outputBytes, derived.size, "${vector.id}: derived length")
        }
    }

    @Test
    fun pbkdf2SixtyFourByteOutputMatchesTheThirtyTwoBytePrefix() {
        // ETM 需要 enc||mac 两段共 64B。这条断言保证「派生 64B 再切分」与「派生 32B」
        // 前缀一致，所以换用两段不会悄悄改变加密侧密钥。
        val short = BackupCryptoKatVectors.pbkdf2.first { it.outputBytes == 32 && it.id == "utf8_secret_c1000" }
        val long = BackupCryptoKatVectors.pbkdf2.first { it.outputBytes == 64 }
        assertContentEquals(short.expected, long.expected.copyOfRange(0, 32))
    }

    @Test
    fun base32MatchesRfc4648Vectors() {
        for (vector in BackupCryptoKatVectors.base32) {
            assertEquals(vector.encoded, Base32.encode(vector.input), "${vector.id}: encode")
            assertContentEquals(vector.input, Base32.decode(vector.encoded), "${vector.id}: decode")
        }
    }

    @Test
    fun recoveryCodeNormalizesCaseAndSeparators() {
        val source = BackupCryptoKatVectors.base32.first { it.id == "fixed12_recovery_shape" }
        val canonical = source.encoded
        assertEquals(20, canonical.length, "12B 恢复码应为 20 个 base32 字符")
        for (variant in listOf(
            canonical.lowercase(),
            canonical.chunked(5).joinToString("-"),
            canonical.chunked(5).joinToString(" "),
            "  " + canonical.lowercase().chunked(5).joinToString(" ") + " ",
        )) {
            assertContentEquals(source.input, Base32.decode(variant), "normalized variant: $variant")
        }
    }

    @Test
    fun base32RejectsMalformedInput() {
        assertNull(Base32.decode("MY======"), "padded form is not what we emit")
        assertNull(Base32.decode("MZ!"), "out-of-alphabet character")
        assertNull(Base32.decode("MZX"), "length encode() can never produce")
        assertNull(Base32.decode("M"), "single character holds no whole byte")
        assertNull(Base32.decode("MZB"), "unused tail bits must be zero")
        assertNull(Base32.decode("0O1I"), "look-alike digits are not folded into letters")
        assertNotNull(Base32.decode("MY"))
        assertContentEquals(ByteArray(0), Base32.decode(""))
    }

    // --- ETM 负例 ---

    @Test
    fun flippedTagIsRejected() {
        val vector = BackupCryptoKatVectors.ctr.first { it.data.isNotEmpty() }
        val (encKey, macKey) = etmKeys(vector)
        val sealed = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, "aad".encodeToByteArray(), vector.data))
        val tampered = sealed.tag.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        assertNull(BackupEtm.open(encKey, macKey, vector.iv, "aad".encodeToByteArray(), sealed.ciphertext, tampered))
    }

    @Test
    fun flippedCiphertextBitIsRejected() {
        val vector = BackupCryptoKatVectors.ctr.first { it.data.size >= 16 }
        val (encKey, macKey) = etmKeys(vector)
        val sealed = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, ByteArray(0), vector.data))
        val tampered = sealed.ciphertext.copyOf().also { it[0] = (it[0].toInt() xor 0x80).toByte() }
        assertNull(BackupEtm.open(encKey, macKey, vector.iv, ByteArray(0), tampered, sealed.tag))
    }

    @Test
    fun changingIvInvalidatesTheMac() {
        // MAC 输入绑了 iv：换 iv 必须解不开，否则「同密文配新 iv」就成了可移植的篡改面。
        val vector = BackupCryptoKatVectors.ctr.first { it.data.isNotEmpty() }
        val (encKey, macKey) = etmKeys(vector)
        val sealed = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, ByteArray(0), vector.data))
        val otherIv = vector.iv.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        assertNull(BackupEtm.open(encKey, macKey, otherIv, ByteArray(0), sealed.ciphertext, sealed.tag))
    }

    @Test
    fun aadIsBoundSoCrossSlotReplayFails() {
        // 串槽重放的机制原型：同一密钥、同一 iv/ct/tag，只把 AAD 里的槽位标识换一位。
        val vector = BackupCryptoKatVectors.ctr.first { it.data.isNotEmpty() }
        val (encKey, macKey) = etmKeys(vector)
        val slotA = "wrap:0:password".encodeToByteArray()
        val slotB = "wrap:1:recovery".encodeToByteArray()
        val sealedA = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, slotA, vector.data))
        assertNull(
            BackupEtm.open(encKey, macKey, vector.iv, slotB, sealedA.ciphertext, sealedA.tag),
            "AAD mismatch must fail authentication",
        )
        // 反向：按 slotB 封的，也不能在 slotA 下解开。
        val sealedB = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, slotB, vector.data))
        assertNull(BackupEtm.open(encKey, macKey, vector.iv, slotA, sealedB.ciphertext, sealedB.tag))
    }

    @Test
    fun macInputIsUnambiguousAboutAadAndCiphertextBoundary() {
        // 若 MAC 输入只是 iv||aad||ct 的裸拼接，则 (aad=AB, ct=C) 与 (aad=A, ct=BC) 会算出同一个 tag，
        // 给攻击者移动字段边界的机会。长度前缀必须把它挡住。
        val vector = BackupCryptoKatVectors.ctr.first { it.data.size >= 16 }
        val (encKey, macKey) = etmKeys(vector)
        val ab = byteArrayOf(0x41, 0x42)
        val c = byteArrayOf(0x43)
        val first = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, ab, c))
        val second = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, ab.copyOfRange(0, 1), byteArrayOf(0x42, 0x43)))
        assertTrue(!first.tag.contentEquals(second.tag), "AAD/ct 边界必须唯一")
    }

    @Test
    fun iterationTamperingChangesTheDerivedKey() {
        // 降 iter 省算力：拦住它的是 KEK 本身随迭代次数变化（PBKDF2 的输入），不是 AAD 里重写了 iter。
        val salt = BackupCryptoKatVectors.pbkdf2.first { it.iterations == 1 }.salt
        val honest = BackupCrypto.pbkdf2Sha256("password", salt, 4096, BACKUP_DERIVED_BYTES)
        val attacker = BackupCrypto.pbkdf2Sha256("password", salt, 1, BACKUP_DERIVED_BYTES)
        assertTrue(!honest.contentEquals(attacker), "PBKDF2 must depend on the iteration count")
        val vector = BackupCryptoKatVectors.ctr.first { it.data.isNotEmpty() }
        val wrapped = assertNotNull(
            BackupEtm.seal(
                honest.copyOfRange(0, BACKUP_AES_KEY_BYTES),
                honest.copyOfRange(BACKUP_AES_KEY_BYTES, BACKUP_DERIVED_BYTES),
                vector.iv,
                salt,
                vector.data,
            ),
        )
        assertNull(
            BackupEtm.open(
                attacker.copyOfRange(0, BACKUP_AES_KEY_BYTES),
                attacker.copyOfRange(BACKUP_AES_KEY_BYTES, BACKUP_DERIVED_BYTES),
                vector.iv,
                salt,
                wrapped.ciphertext,
                wrapped.tag,
            ),
            "a cheapened KEK must not unwrap the slot",
        )
    }

    @Test
    fun wrongKeyIsRejected() {
        val vector = BackupCryptoKatVectors.ctr.first { it.data.isNotEmpty() }
        val (encKey, macKey) = etmKeys(vector)
        val sealed = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, ByteArray(0), vector.data))
        val otherEnc = BackupCrypto.randomBytes(BACKUP_AES_KEY_BYTES)
        val otherMac = BackupCrypto.randomBytes(BACKUP_AES_KEY_BYTES)
        assertNull(BackupEtm.open(otherEnc, macKey, vector.iv, ByteArray(0), sealed.ciphertext, sealed.tag))
        assertNull(BackupEtm.open(encKey, otherMac, vector.iv, ByteArray(0), sealed.ciphertext, sealed.tag))
    }

    @Test
    fun emptyPlaintextRoundTripsThroughEtm() {
        val vector = BackupCryptoKatVectors.ctr.first { it.data.isEmpty() }
        val (encKey, macKey) = etmKeys(vector)
        val sealed = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, "aad".encodeToByteArray(), ByteArray(0)))
        assertEquals(0, sealed.ciphertext.size, "CTR must not invent bytes for empty input")
        assertEquals(BACKUP_HMAC_TAG_BYTES, sealed.tag.size, "empty plaintext still needs a full tag")
        assertContentEquals(ByteArray(0), BackupEtm.open(encKey, macKey, vector.iv, "aad".encodeToByteArray(), sealed.ciphertext, sealed.tag))
    }

    // --- 参数与 facade ---

    @Test
    fun invalidParameterLengthsReturnNull() {
        val vector = BackupCryptoKatVectors.ctr.first { it.data.isNotEmpty() }
        val (encKey, macKey) = etmKeys(vector)
        assertNull(BackupCryptoPrimitive.aesBlockEncrypt(vector.key.copyOfRange(0, 31), ByteArray(16)))
        assertNull(BackupCryptoPrimitive.aesBlockEncrypt(vector.key, ByteArray(15)))
        assertNull(backupAesCtrXor(vector.key.copyOfRange(0, 16), vector.iv, vector.data))
        assertNull(backupAesCtrXor(vector.key, vector.iv.copyOfRange(0, 12), vector.data))
        assertNull(BackupCrypto.seal(vector.key.copyOfRange(0, 16), macKey, vector.iv, ByteArray(0), vector.data))
        assertNull(BackupCrypto.seal(encKey, macKey.copyOfRange(0, 16), vector.iv, ByteArray(0), vector.data))
        assertNull(BackupCrypto.seal(encKey, macKey, vector.iv.copyOfRange(0, 12), ByteArray(0), vector.data))
        assertNull(
            BackupCrypto.open(
                encKey,
                macKey,
                vector.iv,
                ByteArray(0),
                vector.ciphertext,
                ByteArray(BACKUP_HMAC_TAG_BYTES - 1),
            ),
        )
        assertNull(BackupCryptoPrimitive.hmacSha256(ByteArray(0), vector.data), "empty key is out of contract")
    }

    @Test
    fun macVerifyHappensBeforeDecrypt() {
        // 结构性保证：MAC 不匹配时 open 返回 null。CTR 只是 XOR，一旦「先解密」就会把
        // 未认证明文留在返回值里，所以这条断言守的是 ETM 的顺序而不是结果对不对。
        val vector = BackupCryptoKatVectors.ctr.first { it.data.size >= 32 }
        val (encKey, macKey) = etmKeys(vector)
        val sealed = assertNotNull(BackupEtm.seal(encKey, macKey, vector.iv, ByteArray(0), vector.data))
        val forged = sealed.ciphertext.copyOf().also { it[17] = (it[17].toInt() xor 0xff).toByte() }
        val opened = BackupEtm.open(encKey, macKey, vector.iv, ByteArray(0), forged, sealed.tag)
        assertNull(opened, "authentication must be checked before any plaintext is produced")
    }

    @Test
    fun randomBytesAreSizedAndUnique() {
        val first = BackupCrypto.randomBytes(32)
        val second = BackupCrypto.randomBytes(32)
        assertEquals(32, first.size)
        assertEquals(12, BackupCrypto.randomBytes(12).size)
        assertEquals(64, BackupCrypto.randomBytes(BACKUP_DEK_BYTES).size)
        assertTrue(!first.contentEquals(second), "two CSPRNG draws must differ")
        assertTrue(first.any { it != 0.toByte() }, "CSPRNG output must not be all zeros")
    }

    @Test
    fun facadeRejectsInvalidArguments() {
        assertFailsWith<IllegalArgumentException> { BackupCrypto.randomBytes(0) }
        assertFailsWith<IllegalArgumentException> { BackupCrypto.pbkdf2Sha256("password", ByteArray(0), 1000, 32) }
        assertFailsWith<IllegalArgumentException> { BackupCrypto.pbkdf2Sha256("password", ByteArray(16), 0, 32) }
        assertFailsWith<IllegalArgumentException> { BackupCrypto.pbkdf2Sha256("password", ByteArray(16), 1000, 0) }
        assertFailsWith<IllegalArgumentException> { BackupCrypto.pbkdf2Sha256("password", ByteArray(16), 1000, 65) }
    }
}
