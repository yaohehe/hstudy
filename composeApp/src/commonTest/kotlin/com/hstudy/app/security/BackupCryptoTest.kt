package com.hstudy.app.security

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * P0-2 Step 1：密码原语的 known-answer 与负例。
 *
 * 向量由 scripts/gen_backup_crypto_kat.mjs 从 Node/OpenSSL 生成（含 NIST SP 800-38D C.3
 * Case 13/14 锚点与 RFC 4648 §10 base32 例）。commonTest 会被每个 target 编译执行，
 * 因此同一批断言既是 Android 的实测，也是 CI iOS 腿对 CommonCrypto 桥的证伪工具。
 */
class BackupCryptoTest {
    @Test
    fun gcmEncryptMatchesOpenSslVectors() {
        assertTrue(BackupCryptoKatVectors.gcm.isNotEmpty())
        for (vector in BackupCryptoKatVectors.gcm) {
            val result = BackupCrypto.aesGcmEncrypt(vector.key, vector.iv, vector.aad, vector.plaintext)
            assertNotNull(result, "${vector.id}: encrypt returned null")
            assertContentEquals(vector.ciphertext, result.ciphertext, "${vector.id}: ciphertext")
            assertContentEquals(vector.tag, result.tag, "${vector.id}: tag")
            assertEquals(vector.plaintext.size, result.ciphertext.size, "${vector.id}: ct length")
            assertEquals(BACKUP_GCM_TAG_BYTES, result.tag.size, "${vector.id}: tag length")
        }
    }

    @Test
    fun gcmDecryptMatchesOpenSslVectors() {
        for (vector in BackupCryptoKatVectors.gcm) {
            val plaintext = BackupCrypto.aesGcmDecrypt(
                key = vector.key,
                iv = vector.iv,
                aad = vector.aad,
                ciphertext = vector.ciphertext,
                tag = vector.tag,
            )
            assertContentEquals(vector.plaintext, plaintext, "${vector.id}: decrypt")
        }
    }

    @Test
    fun nistPublishedAnchorsAreCovered() {
        val anchors = BackupCryptoKatVectors.gcm.filter { it.nistPublished }
        assertEquals(2, anchors.size, "NIST C.3 Case 13/14 锚点必须留在向量表里")
        val empty = anchors.first { it.plaintext.isEmpty() }
        assertEquals(0, empty.ciphertext.size, "空明文不得产出密文字节")
    }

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

    @Test
    fun flippedTagIsRejected() {
        val vector = BackupCryptoKatVectors.gcm.first { it.plaintext.isNotEmpty() }
        val tampered = vector.tag.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        assertNull(
            BackupCrypto.aesGcmDecrypt(vector.key, vector.iv, vector.aad, vector.ciphertext, tampered),
            "1-bit tag change must not decrypt",
        )
    }

    @Test
    fun flippedCiphertextBitIsRejected() {
        val vector = BackupCryptoKatVectors.gcm.last { it.plaintext.isNotEmpty() }
        val tampered = vector.ciphertext.copyOf().also { it[0] = (it[0].toInt() xor 0x80).toByte() }
        assertNull(
            BackupCrypto.aesGcmDecrypt(vector.key, vector.iv, vector.aad, tampered, vector.tag),
            "1-bit ciphertext change must not decrypt",
        )
    }

    @Test
    fun crossSlotReplayIsRejectedByAadBinding() {
        // 串槽重放的机制原型：同一 DEK、同一 iv/ct/tag，只把 AAD 里的槽位标识换一位。
        val vector = BackupCryptoKatVectors.gcm.first { it.aad.isNotEmpty() && it.plaintext.isNotEmpty() }
        val otherSlotAad = vector.aad.copyOf().also { it[it.lastIndex] = '1'.code.toByte() }
        assertNull(
            BackupCrypto.aesGcmDecrypt(vector.key, vector.iv, otherSlotAad, vector.ciphertext, vector.tag),
            "AAD mismatch must fail authentication",
        )
        val replayed = assertNotNull(
            BackupCrypto.aesGcmEncrypt(vector.key, vector.iv, otherSlotAad, vector.plaintext),
            "encrypt under the other slot label must still work",
        )
        assertNull(
            BackupCrypto.aesGcmDecrypt(vector.key, vector.iv, vector.aad, replayed.ciphertext, replayed.tag),
            "ciphertext wrapped for one slot must not unwrap under the other slot's AAD",
        )
    }

    @Test
    fun iterationTamperingIsRejected() {
        // 降 iter 省算力 / 改 iter 的机制原型：iter 进 AAD 之前，KEK 本身就已不同，解包必然失败。
        val salt = BackupCryptoKatVectors.pbkdf2.first { it.iterations == 1 }.salt
        val honest = BackupCrypto.pbkdf2Sha256("password", salt, 4096, BACKUP_AES_KEY_BYTES)
        val attacker = BackupCrypto.pbkdf2Sha256("password", salt, 1, BACKUP_AES_KEY_BYTES)
        assertTrue(!honest.contentEquals(attacker), "PBKDF2 must depend on the iteration count")
        val plaintext = "hstudy".encodeToByteArray()
        val iv = ByteArray(BACKUP_GCM_IV_BYTES) { (it + 1).toByte() }
        val wrapped = BackupCrypto.aesGcmEncrypt(honest, iv, salt, plaintext)
        assertNotNull(wrapped)
        assertNull(BackupCrypto.aesGcmDecrypt(attacker, iv, salt, wrapped.ciphertext, wrapped.tag))
    }

    @Test
    fun wrongKeyIsRejected() {
        val vector = BackupCryptoKatVectors.gcm.first { it.plaintext.isNotEmpty() }
        val otherKey = BackupCrypto.randomBytes(BACKUP_AES_KEY_BYTES)
        assertNull(
            BackupCrypto.aesGcmDecrypt(otherKey, vector.iv, vector.aad, vector.ciphertext, vector.tag),
            "a different DEK must not authenticate",
        )
    }

    @Test
    fun invalidParameterLengthsReturnNull() {
        val vector = BackupCryptoKatVectors.gcm.first { it.plaintext.isNotEmpty() }
        assertNull(BackupCrypto.aesGcmEncrypt(vector.key.copyOf(31), vector.iv, vector.aad, vector.plaintext))
        assertNull(BackupCrypto.aesGcmEncrypt(vector.key, vector.iv.copyOf(11), vector.aad, vector.plaintext))
        assertNull(BackupCrypto.aesGcmDecrypt(vector.key, vector.iv, vector.aad, vector.ciphertext, vector.tag.copyOf(15)))
        assertNull(BackupCrypto.aesGcmDecrypt(vector.key.copyOf(16), vector.iv, vector.aad, vector.ciphertext, vector.tag))
        // 原语自身也要挡住越界调用（facade 之外的路径同样不可产出未定义密文）。
        assertNull(BackupCryptoPrimitive.aesGcmEncrypt(vector.key.copyOf(33), vector.iv, vector.aad, vector.plaintext))
        assertNull(BackupCryptoPrimitive.aesGcmDecrypt(vector.key, vector.iv.copyOf(13), vector.aad, vector.ciphertext, vector.tag))
    }

    @Test
    fun emptyPlaintextRoundTrips() {
        val vector = BackupCryptoKatVectors.gcm.first { it.plaintext.isEmpty() }
        val result = assertNotNull(
            BackupCrypto.aesGcmEncrypt(vector.key, vector.iv, vector.aad, ByteArray(0)),
            "empty plaintext must encrypt",
        )
        assertEquals(0, result.ciphertext.size)
        assertContentEquals(vector.tag, result.tag)
        assertContentEquals(ByteArray(0), BackupCrypto.aesGcmDecrypt(vector.key, vector.iv, vector.aad, result.ciphertext, result.tag))
    }

    @Test
    fun randomBytesAreSizedAndUnique() {
        val first = BackupCrypto.randomBytes(32)
        val second = BackupCrypto.randomBytes(32)
        assertEquals(32, first.size)
        assertEquals(12, BackupCrypto.randomBytes(12).size)
        assertTrue(!first.contentEquals(second), "two CSPRNG draws must differ")
        assertTrue(first.any { it != 0.toByte() }, "CSPRNG output must not be all zeros")
    }

    @Test
    fun facadeRejectsInvalidArguments() {
        assertFailsWith<IllegalArgumentException> { BackupCrypto.randomBytes(0) }
        assertFailsWith<IllegalArgumentException> {
            BackupCrypto.pbkdf2Sha256("password", ByteArray(0), 1000, 32)
        }
        assertFailsWith<IllegalArgumentException> {
            BackupCrypto.pbkdf2Sha256("password", ByteArray(16), 0, 32)
        }
        assertFailsWith<IllegalArgumentException> {
            BackupCrypto.pbkdf2Sha256("password", ByteArray(16), 1000, 0)
        }
    }
}
