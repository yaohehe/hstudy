// GENERATED FILE — DO NOT EDIT BY HAND.
//
// 生成器：scripts/gen_backup_crypto_kat.mjs
// 再生成（仓库根目录，Node.js）：node scripts/gen_backup_crypto_kat.mjs
// 工具链：Node v24.15.0（OpenSSL 3.5.5）
//
// 来源与可信度：
// - **ECB 在这里只当块伪随机函数用**（CTR 的定义式是 keystream_i = E(K, counter_i)），
//   没有任何业务数据直接用 ECB 加密。数据加密一律走 CTR + HMAC 的 ETM 构造。
// - AES-256-ECB 首个用例锚定 NIST SP 800-38D §C.3 Case 14 的发布密文
//   cea7403d4d606b6e074ec5d3baf39d18：该用例明文全零，故密文就是首个密钥流块
//   E(0^256, 0^96||00000002)。新原语因此挂在发布值上，而不是挂在任何人的记忆上。
// - AES-256-CTR 向量由「脚本自己从 ECB 拼出的计数器」产出，并已与 Node 原生 aes-256-ctr
//   逐字节对撞通过；这等于先证明了 16B 大端递增的计数器约定与 OpenSSL 一致。
// - HMAC-SHA256 与 PBKDF2 的 c=1 定义式互校（PBKDF2 在 iOS/K/N 上已实测全绿）。
// - PBKDF2 与 Base32 段落与上一版同源，未做无谓改动（iOS 侧已全绿）。
// - 全部输入为常量（无 CSPRNG），重跑逐字节复现。
//
// 覆盖：ECB 6 例；CTR 空/1/15/16/17/64/273B、UTF-8 混排、计数器近回绕边界；
// HMAC 空key空数据到 135B 长 key；PBKDF2 迭代 1/2/1000/100000/600000 与 16/32/64B 输出；
// RFC 4648 base32 全表 + 12B→20 字符恢复码形态。

package com.hstudy.app.security

internal class EcbKatVector(
    val id: String,
    val key: ByteArray,
    val block: ByteArray,
    val expected: ByteArray,
)

internal class CtrKatVector(
    val id: String,
    val key: ByteArray,
    val iv: ByteArray,
    val data: ByteArray,
    val ciphertext: ByteArray,
)

internal class HmacKatVector(
    val id: String,
    val key: ByteArray,
    val data: ByteArray,
    val tag: ByteArray,
)

internal class Pbkdf2KatVector(
    val id: String,
    val secret: ByteArray,
    val salt: ByteArray,
    val iterations: Int,
    val outputBytes: Int,
    val expected: ByteArray,
)

internal class Base32KatVector(
    val id: String,
    val input: ByteArray,
    val encoded: String,
)

internal object BackupCryptoKatVectors {
    val ecb: List<EcbKatVector> = listOf(
        EcbKatVector(
            id = "nist_derived_zero_key_counter2",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            block = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x02.toByte(),
            ),
            expected = byteArrayOf(
                0xce.toByte(), 0xa7.toByte(), 0x40.toByte(), 0x3d.toByte(), 0x4d.toByte(), 0x60.toByte(), 0x6b.toByte(), 0x6e.toByte(),
                0x07.toByte(), 0x4e.toByte(), 0xc5.toByte(), 0xd3.toByte(), 0xba.toByte(), 0xf3.toByte(), 0x9d.toByte(), 0x18.toByte(),
            ),
        ),
        EcbKatVector(
            id = "zero_key_zero_block",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            block = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            expected = byteArrayOf(
                0xdc.toByte(), 0x95.toByte(), 0xc0.toByte(), 0x78.toByte(), 0xa2.toByte(), 0x40.toByte(), 0x89.toByte(), 0x89.toByte(),
                0xad.toByte(), 0x48.toByte(), 0xa2.toByte(), 0x14.toByte(), 0x92.toByte(), 0x84.toByte(), 0x20.toByte(), 0x87.toByte(),
            ),
        ),
        EcbKatVector(
            id = "alt_key_zero_block",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            block = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            expected = byteArrayOf(
                0x69.toByte(), 0x8b.toByte(), 0x67.toByte(), 0x8d.toByte(), 0x93.toByte(), 0x7f.toByte(), 0xa9.toByte(), 0xbe.toByte(),
                0x7a.toByte(), 0x61.toByte(), 0xe2.toByte(), 0x04.toByte(), 0x3a.toByte(), 0x2e.toByte(), 0x7a.toByte(), 0x4e.toByte(),
            ),
        ),
        EcbKatVector(
            id = "alt_key_pattern_block",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            block = byteArrayOf(
                0x03.toByte(), 0x0a.toByte(), 0x11.toByte(), 0x18.toByte(), 0x1f.toByte(), 0x26.toByte(), 0x2d.toByte(), 0x34.toByte(),
                0x3b.toByte(), 0x42.toByte(), 0x49.toByte(), 0x50.toByte(), 0x57.toByte(), 0x5e.toByte(), 0x65.toByte(), 0x6c.toByte(),
            ),
            expected = byteArrayOf(
                0x79.toByte(), 0xbe.toByte(), 0x28.toByte(), 0x64.toByte(), 0x20.toByte(), 0xfb.toByte(), 0x8f.toByte(), 0x02.toByte(),
                0x7f.toByte(), 0x76.toByte(), 0x8c.toByte(), 0x21.toByte(), 0xbf.toByte(), 0xdb.toByte(), 0xd0.toByte(), 0x71.toByte(),
            ),
        ),
        EcbKatVector(
            id = "zero_key_ones_block",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            block = byteArrayOf(
                0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(),
                0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(),
            ),
            expected = byteArrayOf(
                0xac.toByte(), 0xda.toByte(), 0xce.toByte(), 0x80.toByte(), 0x78.toByte(), 0xa3.toByte(), 0x2b.toByte(), 0x1a.toByte(),
                0x18.toByte(), 0x2b.toByte(), 0xfa.toByte(), 0x49.toByte(), 0x87.toByte(), 0xca.toByte(), 0x13.toByte(), 0x47.toByte(),
            ),
        ),
        EcbKatVector(
            id = "mixed_key_utf8ish_block",
            key = byteArrayOf(
                0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte(), 0x06.toByte(), 0x07.toByte(), 0x08.toByte(),
                0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte(), 0x06.toByte(), 0x07.toByte(), 0x08.toByte(),
                0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte(), 0x06.toByte(), 0x07.toByte(), 0x08.toByte(),
                0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte(), 0x06.toByte(), 0x07.toByte(), 0x08.toByte(),
            ),
            block = byteArrayOf(
                0x68.toByte(), 0x73.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x2d.toByte(), 0x65.toByte(),
                0x63.toByte(), 0x62.toByte(), 0x2d.toByte(), 0x62.toByte(), 0x6c.toByte(), 0x6b.toByte(), 0x31.toByte(), 0x36.toByte(),
            ),
            expected = byteArrayOf(
                0xc5.toByte(), 0xf5.toByte(), 0xaf.toByte(), 0x58.toByte(), 0x10.toByte(), 0xf4.toByte(), 0x40.toByte(), 0xee.toByte(),
                0xad.toByte(), 0x6c.toByte(), 0xa3.toByte(), 0x20.toByte(), 0x1b.toByte(), 0x17.toByte(), 0x19.toByte(), 0x4c.toByte(),
            ),
        ),
    )

    val ctr: List<CtrKatVector> = listOf(
        CtrKatVector(
            id = "empty",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            data = byteArrayOf(),
            ciphertext = byteArrayOf(),
        ),
        CtrKatVector(
            id = "byte1",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            data = byteArrayOf(0xa5.toByte()),
            ciphertext = byteArrayOf(0x79.toByte()),
        ),
        CtrKatVector(
            id = "block15_partial",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            data = byteArrayOf(
                0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(),
                0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(), 0x5a.toByte(),
            ),
            ciphertext = byteArrayOf(
                0x86.toByte(), 0xcf.toByte(), 0x9a.toByte(), 0x22.toByte(), 0xf8.toByte(), 0x1a.toByte(), 0xd3.toByte(), 0xd3.toByte(),
                0xf7.toByte(), 0x12.toByte(), 0xf8.toByte(), 0x4e.toByte(), 0xc8.toByte(), 0xde.toByte(), 0x7a.toByte(),
            ),
        ),
        CtrKatVector(
            id = "block16_exact",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            data = byteArrayOf(
                0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(),
                0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(), 0x3c.toByte(),
            ),
            ciphertext = byteArrayOf(
                0xe0.toByte(), 0xa9.toByte(), 0xfc.toByte(), 0x44.toByte(), 0x9e.toByte(), 0x7c.toByte(), 0xb5.toByte(), 0xb5.toByte(),
                0x91.toByte(), 0x74.toByte(), 0x9e.toByte(), 0x28.toByte(), 0xae.toByte(), 0xb8.toByte(), 0x1c.toByte(), 0xbb.toByte(),
            ),
        ),
        CtrKatVector(
            id = "block17_two_blocks",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            iv = byteArrayOf(
                0x6a.toByte(), 0x21.toByte(), 0xf0.toByte(), 0xc3.toByte(), 0xb7.toByte(), 0xd4.toByte(), 0x8e.toByte(), 0x15.toByte(),
                0x92.toByte(), 0xa6.toByte(), 0x0f.toByte(), 0xfc.toByte(), 0x00.toByte(), 0x11.toByte(), 0x22.toByte(), 0x33.toByte(),
            ),
            data = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(),
            ),
            ciphertext = byteArrayOf(
                0xdd.toByte(), 0x62.toByte(), 0x42.toByte(), 0xd8.toByte(), 0x38.toByte(), 0xb5.toByte(), 0xd5.toByte(), 0xdb.toByte(),
                0xde.toByte(), 0x5c.toByte(), 0x86.toByte(), 0xa8.toByte(), 0xc0.toByte(), 0x26.toByte(), 0x32.toByte(), 0x5f.toByte(),
                0xc2.toByte(),
            ),
        ),
        CtrKatVector(
            id = "pattern64",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            iv = byteArrayOf(
                0x6a.toByte(), 0x21.toByte(), 0xf0.toByte(), 0xc3.toByte(), 0xb7.toByte(), 0xd4.toByte(), 0x8e.toByte(), 0x15.toByte(),
                0x92.toByte(), 0xa6.toByte(), 0x0f.toByte(), 0xfc.toByte(), 0x00.toByte(), 0x11.toByte(), 0x22.toByte(), 0x33.toByte(),
            ),
            data = byteArrayOf(
                0x03.toByte(), 0x0a.toByte(), 0x11.toByte(), 0x18.toByte(), 0x1f.toByte(), 0x26.toByte(), 0x2d.toByte(), 0x34.toByte(),
                0x3b.toByte(), 0x42.toByte(), 0x49.toByte(), 0x50.toByte(), 0x57.toByte(), 0x5e.toByte(), 0x65.toByte(), 0x6c.toByte(),
                0x73.toByte(), 0x7a.toByte(), 0x81.toByte(), 0x88.toByte(), 0x8f.toByte(), 0x96.toByte(), 0x9d.toByte(), 0xa4.toByte(),
                0xab.toByte(), 0xb2.toByte(), 0xb9.toByte(), 0xc0.toByte(), 0xc7.toByte(), 0xce.toByte(), 0xd5.toByte(), 0xdc.toByte(),
                0xe3.toByte(), 0xea.toByte(), 0xf1.toByte(), 0xf8.toByte(), 0xff.toByte(), 0x06.toByte(), 0x0d.toByte(), 0x14.toByte(),
                0x1b.toByte(), 0x22.toByte(), 0x29.toByte(), 0x30.toByte(), 0x37.toByte(), 0x3e.toByte(), 0x45.toByte(), 0x4c.toByte(),
                0x53.toByte(), 0x5a.toByte(), 0x61.toByte(), 0x68.toByte(), 0x6f.toByte(), 0x76.toByte(), 0x7d.toByte(), 0x84.toByte(),
                0x8b.toByte(), 0x92.toByte(), 0x99.toByte(), 0xa0.toByte(), 0xa7.toByte(), 0xae.toByte(), 0xb5.toByte(), 0xbc.toByte(),
            ),
            ciphertext = byteArrayOf(
                0xde.toByte(), 0x68.toByte(), 0x53.toByte(), 0xc0.toByte(), 0x27.toByte(), 0x93.toByte(), 0xf8.toByte(), 0xef.toByte(),
                0xe5.toByte(), 0x1e.toByte(), 0xcf.toByte(), 0xf8.toByte(), 0x97.toByte(), 0x78.toByte(), 0x57.toByte(), 0x33.toByte(),
                0xb1.toByte(), 0x3c.toByte(), 0x09.toByte(), 0x40.toByte(), 0x9f.toByte(), 0xf3.toByte(), 0x79.toByte(), 0x57.toByte(),
                0x86.toByte(), 0xf8.toByte(), 0x86.toByte(), 0x15.toByte(), 0x5f.toByte(), 0x66.toByte(), 0xdc.toByte(), 0xc9.toByte(),
                0x2e.toByte(), 0x08.toByte(), 0x96.toByte(), 0x79.toByte(), 0xbf.toByte(), 0x7d.toByte(), 0x2b.toByte(), 0xbc.toByte(),
                0xd1.toByte(), 0x4b.toByte(), 0x96.toByte(), 0x8b.toByte(), 0xd2.toByte(), 0xd7.toByte(), 0xe5.toByte(), 0xe0.toByte(),
                0x16.toByte(), 0xcf.toByte(), 0x58.toByte(), 0x2b.toByte(), 0x24.toByte(), 0x45.toByte(), 0x9e.toByte(), 0x8d.toByte(),
                0x0d.toByte(), 0xf0.toByte(), 0x56.toByte(), 0xd1.toByte(), 0xe9.toByte(), 0x94.toByte(), 0x51.toByte(), 0x1d.toByte(),
            ),
        ),
        CtrKatVector(
            id = "pattern273_multiblock",
            key = byteArrayOf(
                0xf0.toByte(), 0xe1.toByte(), 0xd2.toByte(), 0xc3.toByte(), 0xb4.toByte(), 0xa5.toByte(), 0x96.toByte(), 0x87.toByte(),
                0xf0.toByte(), 0xe1.toByte(), 0xd2.toByte(), 0xc3.toByte(), 0xb4.toByte(), 0xa5.toByte(), 0x96.toByte(), 0x87.toByte(),
                0xf0.toByte(), 0xe1.toByte(), 0xd2.toByte(), 0xc3.toByte(), 0xb4.toByte(), 0xa5.toByte(), 0x96.toByte(), 0x87.toByte(),
                0xf0.toByte(), 0xe1.toByte(), 0xd2.toByte(), 0xc3.toByte(), 0xb4.toByte(), 0xa5.toByte(), 0x96.toByte(), 0x87.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x11.toByte(), 0x22.toByte(), 0x33.toByte(), 0x44.toByte(), 0x55.toByte(), 0x66.toByte(), 0x77.toByte(),
                0x88.toByte(), 0x99.toByte(), 0xaa.toByte(), 0xbb.toByte(), 0xcc.toByte(), 0xdd.toByte(), 0xee.toByte(), 0xff.toByte(),
            ),
            data = byteArrayOf(
                0x03.toByte(), 0x0a.toByte(), 0x11.toByte(), 0x18.toByte(), 0x1f.toByte(), 0x26.toByte(), 0x2d.toByte(), 0x34.toByte(),
                0x3b.toByte(), 0x42.toByte(), 0x49.toByte(), 0x50.toByte(), 0x57.toByte(), 0x5e.toByte(), 0x65.toByte(), 0x6c.toByte(),
                0x73.toByte(), 0x7a.toByte(), 0x81.toByte(), 0x88.toByte(), 0x8f.toByte(), 0x96.toByte(), 0x9d.toByte(), 0xa4.toByte(),
                0xab.toByte(), 0xb2.toByte(), 0xb9.toByte(), 0xc0.toByte(), 0xc7.toByte(), 0xce.toByte(), 0xd5.toByte(), 0xdc.toByte(),
                0xe3.toByte(), 0xea.toByte(), 0xf1.toByte(), 0xf8.toByte(), 0xff.toByte(), 0x06.toByte(), 0x0d.toByte(), 0x14.toByte(),
                0x1b.toByte(), 0x22.toByte(), 0x29.toByte(), 0x30.toByte(), 0x37.toByte(), 0x3e.toByte(), 0x45.toByte(), 0x4c.toByte(),
                0x53.toByte(), 0x5a.toByte(), 0x61.toByte(), 0x68.toByte(), 0x6f.toByte(), 0x76.toByte(), 0x7d.toByte(), 0x84.toByte(),
                0x8b.toByte(), 0x92.toByte(), 0x99.toByte(), 0xa0.toByte(), 0xa7.toByte(), 0xae.toByte(), 0xb5.toByte(), 0xbc.toByte(),
                0xc3.toByte(), 0xca.toByte(), 0xd1.toByte(), 0xd8.toByte(), 0xdf.toByte(), 0xe6.toByte(), 0xed.toByte(), 0xf4.toByte(),
                0xfb.toByte(), 0x02.toByte(), 0x09.toByte(), 0x10.toByte(), 0x17.toByte(), 0x1e.toByte(), 0x25.toByte(), 0x2c.toByte(),
                0x33.toByte(), 0x3a.toByte(), 0x41.toByte(), 0x48.toByte(), 0x4f.toByte(), 0x56.toByte(), 0x5d.toByte(), 0x64.toByte(),
                0x6b.toByte(), 0x72.toByte(), 0x79.toByte(), 0x80.toByte(), 0x87.toByte(), 0x8e.toByte(), 0x95.toByte(), 0x9c.toByte(),
                0xa3.toByte(), 0xaa.toByte(), 0xb1.toByte(), 0xb8.toByte(), 0xbf.toByte(), 0xc6.toByte(), 0xcd.toByte(), 0xd4.toByte(),
                0xdb.toByte(), 0xe2.toByte(), 0xe9.toByte(), 0xf0.toByte(), 0xf7.toByte(), 0xfe.toByte(), 0x05.toByte(), 0x0c.toByte(),
                0x13.toByte(), 0x1a.toByte(), 0x21.toByte(), 0x28.toByte(), 0x2f.toByte(), 0x36.toByte(), 0x3d.toByte(), 0x44.toByte(),
                0x4b.toByte(), 0x52.toByte(), 0x59.toByte(), 0x60.toByte(), 0x67.toByte(), 0x6e.toByte(), 0x75.toByte(), 0x7c.toByte(),
                0x83.toByte(), 0x8a.toByte(), 0x91.toByte(), 0x98.toByte(), 0x9f.toByte(), 0xa6.toByte(), 0xad.toByte(), 0xb4.toByte(),
                0xbb.toByte(), 0xc2.toByte(), 0xc9.toByte(), 0xd0.toByte(), 0xd7.toByte(), 0xde.toByte(), 0xe5.toByte(), 0xec.toByte(),
                0xf3.toByte(), 0xfa.toByte(), 0x01.toByte(), 0x08.toByte(), 0x0f.toByte(), 0x16.toByte(), 0x1d.toByte(), 0x24.toByte(),
                0x2b.toByte(), 0x32.toByte(), 0x39.toByte(), 0x40.toByte(), 0x47.toByte(), 0x4e.toByte(), 0x55.toByte(), 0x5c.toByte(),
                0x63.toByte(), 0x6a.toByte(), 0x71.toByte(), 0x78.toByte(), 0x7f.toByte(), 0x86.toByte(), 0x8d.toByte(), 0x94.toByte(),
                0x9b.toByte(), 0xa2.toByte(), 0xa9.toByte(), 0xb0.toByte(), 0xb7.toByte(), 0xbe.toByte(), 0xc5.toByte(), 0xcc.toByte(),
                0xd3.toByte(), 0xda.toByte(), 0xe1.toByte(), 0xe8.toByte(), 0xef.toByte(), 0xf6.toByte(), 0xfd.toByte(), 0x04.toByte(),
                0x0b.toByte(), 0x12.toByte(), 0x19.toByte(), 0x20.toByte(), 0x27.toByte(), 0x2e.toByte(), 0x35.toByte(), 0x3c.toByte(),
                0x43.toByte(), 0x4a.toByte(), 0x51.toByte(), 0x58.toByte(), 0x5f.toByte(), 0x66.toByte(), 0x6d.toByte(), 0x74.toByte(),
                0x7b.toByte(), 0x82.toByte(), 0x89.toByte(), 0x90.toByte(), 0x97.toByte(), 0x9e.toByte(), 0xa5.toByte(), 0xac.toByte(),
                0xb3.toByte(), 0xba.toByte(), 0xc1.toByte(), 0xc8.toByte(), 0xcf.toByte(), 0xd6.toByte(), 0xdd.toByte(), 0xe4.toByte(),
                0xeb.toByte(), 0xf2.toByte(), 0xf9.toByte(), 0x00.toByte(), 0x07.toByte(), 0x0e.toByte(), 0x15.toByte(), 0x1c.toByte(),
                0x23.toByte(), 0x2a.toByte(), 0x31.toByte(), 0x38.toByte(), 0x3f.toByte(), 0x46.toByte(), 0x4d.toByte(), 0x54.toByte(),
                0x5b.toByte(), 0x62.toByte(), 0x69.toByte(), 0x70.toByte(), 0x77.toByte(), 0x7e.toByte(), 0x85.toByte(), 0x8c.toByte(),
                0x93.toByte(), 0x9a.toByte(), 0xa1.toByte(), 0xa8.toByte(), 0xaf.toByte(), 0xb6.toByte(), 0xbd.toByte(), 0xc4.toByte(),
                0xcb.toByte(), 0xd2.toByte(), 0xd9.toByte(), 0xe0.toByte(), 0xe7.toByte(), 0xee.toByte(), 0xf5.toByte(), 0xfc.toByte(),
                0x03.toByte(), 0x0a.toByte(), 0x11.toByte(), 0x18.toByte(), 0x1f.toByte(), 0x26.toByte(), 0x2d.toByte(), 0x34.toByte(),
                0x3b.toByte(), 0x42.toByte(), 0x49.toByte(), 0x50.toByte(), 0x57.toByte(), 0x5e.toByte(), 0x65.toByte(), 0x6c.toByte(),
                0x73.toByte(),
            ),
            ciphertext = byteArrayOf(
                0xce.toByte(), 0xb8.toByte(), 0x8c.toByte(), 0xc1.toByte(), 0x92.toByte(), 0x92.toByte(), 0xc6.toByte(), 0xfa.toByte(),
                0xc9.toByte(), 0xdb.toByte(), 0x9b.toByte(), 0xde.toByte(), 0xf1.toByte(), 0xd9.toByte(), 0x16.toByte(), 0xbf.toByte(),
                0xe0.toByte(), 0x3d.toByte(), 0x08.toByte(), 0x5b.toByte(), 0xc6.toByte(), 0x86.toByte(), 0x32.toByte(), 0x02.toByte(),
                0xa4.toByte(), 0x24.toByte(), 0xc4.toByte(), 0xda.toByte(), 0x2f.toByte(), 0x1e.toByte(), 0x1b.toByte(), 0x62.toByte(),
                0x5b.toByte(), 0xe6.toByte(), 0x9d.toByte(), 0x48.toByte(), 0x8d.toByte(), 0x9e.toByte(), 0xbf.toByte(), 0x7c.toByte(),
                0xe8.toByte(), 0x91.toByte(), 0xcf.toByte(), 0xc7.toByte(), 0xd7.toByte(), 0x8a.toByte(), 0xe5.toByte(), 0x3b.toByte(),
                0xd3.toByte(), 0x5e.toByte(), 0x75.toByte(), 0x9d.toByte(), 0x51.toByte(), 0x09.toByte(), 0xaa.toByte(), 0xf6.toByte(),
                0x6e.toByte(), 0x4d.toByte(), 0x1e.toByte(), 0x3b.toByte(), 0x0d.toByte(), 0x00.toByte(), 0x47.toByte(), 0xa0.toByte(),
                0x67.toByte(), 0x58.toByte(), 0x94.toByte(), 0xce.toByte(), 0xcb.toByte(), 0xa6.toByte(), 0x56.toByte(), 0xa0.toByte(),
                0x2c.toByte(), 0x27.toByte(), 0x55.toByte(), 0xdd.toByte(), 0xe5.toByte(), 0x7c.toByte(), 0x7c.toByte(), 0xef.toByte(),
                0x95.toByte(), 0xa0.toByte(), 0xdc.toByte(), 0x0b.toByte(), 0xf3.toByte(), 0x49.toByte(), 0x1b.toByte(), 0xee.toByte(),
                0x5d.toByte(), 0x42.toByte(), 0x08.toByte(), 0x8d.toByte(), 0x7d.toByte(), 0x0c.toByte(), 0xfb.toByte(), 0x46.toByte(),
                0x3c.toByte(), 0xff.toByte(), 0x92.toByte(), 0x1d.toByte(), 0x02.toByte(), 0x87.toByte(), 0x88.toByte(), 0x18.toByte(),
                0xe1.toByte(), 0x0e.toByte(), 0x1c.toByte(), 0xf2.toByte(), 0xaa.toByte(), 0xa0.toByte(), 0xd9.toByte(), 0x0e.toByte(),
                0xef.toByte(), 0xf9.toByte(), 0x5b.toByte(), 0xac.toByte(), 0x4c.toByte(), 0xd5.toByte(), 0x99.toByte(), 0xdb.toByte(),
                0x92.toByte(), 0xd8.toByte(), 0xe3.toByte(), 0x0f.toByte(), 0xbf.toByte(), 0xf7.toByte(), 0x08.toByte(), 0xae.toByte(),
                0x72.toByte(), 0x15.toByte(), 0x2a.toByte(), 0xf1.toByte(), 0xd9.toByte(), 0x01.toByte(), 0x12.toByte(), 0xbb.toByte(),
                0xf0.toByte(), 0x0b.toByte(), 0xb3.toByte(), 0xc6.toByte(), 0xf1.toByte(), 0xe2.toByte(), 0x54.toByte(), 0xbb.toByte(),
                0x3f.toByte(), 0xd7.toByte(), 0x12.toByte(), 0xfb.toByte(), 0x3b.toByte(), 0x3b.toByte(), 0xe1.toByte(), 0x12.toByte(),
                0xd9.toByte(), 0x56.toByte(), 0xda.toByte(), 0x8a.toByte(), 0x99.toByte(), 0x10.toByte(), 0x4c.toByte(), 0x89.toByte(),
                0x57.toByte(), 0xa7.toByte(), 0x05.toByte(), 0x29.toByte(), 0xe2.toByte(), 0x08.toByte(), 0x3c.toByte(), 0xde.toByte(),
                0x86.toByte(), 0xaf.toByte(), 0x5a.toByte(), 0x36.toByte(), 0x96.toByte(), 0x7f.toByte(), 0xac.toByte(), 0xcb.toByte(),
                0xf9.toByte(), 0x81.toByte(), 0xcd.toByte(), 0xf7.toByte(), 0x7c.toByte(), 0x0f.toByte(), 0x5c.toByte(), 0xaa.toByte(),
                0x2c.toByte(), 0xa3.toByte(), 0x18.toByte(), 0x11.toByte(), 0x39.toByte(), 0xb4.toByte(), 0xb5.toByte(), 0x6f.toByte(),
                0x9d.toByte(), 0xf3.toByte(), 0x90.toByte(), 0xe6.toByte(), 0xc9.toByte(), 0x41.toByte(), 0x15.toByte(), 0x73.toByte(),
                0xf7.toByte(), 0x60.toByte(), 0x3a.toByte(), 0xdf.toByte(), 0x67.toByte(), 0x7e.toByte(), 0xaf.toByte(), 0x12.toByte(),
                0x10.toByte(), 0x80.toByte(), 0xa7.toByte(), 0x71.toByte(), 0x0c.toByte(), 0x34.toByte(), 0xb6.toByte(), 0x48.toByte(),
                0xa4.toByte(), 0x55.toByte(), 0x80.toByte(), 0x26.toByte(), 0x9e.toByte(), 0xbd.toByte(), 0x13.toByte(), 0x90.toByte(),
                0xbe.toByte(), 0xc1.toByte(), 0x9a.toByte(), 0xfb.toByte(), 0x61.toByte(), 0x33.toByte(), 0x5b.toByte(), 0x97.toByte(),
                0xfc.toByte(), 0x40.toByte(), 0x5c.toByte(), 0x90.toByte(), 0xdb.toByte(), 0xf3.toByte(), 0xf9.toByte(), 0xce.toByte(),
                0x0c.toByte(), 0xe6.toByte(), 0xdf.toByte(), 0x5e.toByte(), 0x35.toByte(), 0xf9.toByte(), 0x6f.toByte(), 0xf0.toByte(),
                0xa4.toByte(), 0xba.toByte(), 0xba.toByte(), 0xe7.toByte(), 0x8b.toByte(), 0x01.toByte(), 0x38.toByte(), 0x45.toByte(),
                0xeb.toByte(), 0x42.toByte(), 0xc9.toByte(), 0x22.toByte(), 0x05.toByte(), 0xc1.toByte(), 0x49.toByte(), 0xf4.toByte(),
                0xff.toByte(), 0x00.toByte(), 0x81.toByte(), 0xe6.toByte(), 0xac.toByte(), 0x49.toByte(), 0xa8.toByte(), 0x08.toByte(),
                0x5b.toByte(),
            ),
        ),
        CtrKatVector(
            id = "utf8_mixed",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            iv = byteArrayOf(
                0x6a.toByte(), 0x21.toByte(), 0xf0.toByte(), 0xc3.toByte(), 0xb7.toByte(), 0xd4.toByte(), 0x8e.toByte(), 0x15.toByte(),
                0x92.toByte(), 0xa6.toByte(), 0x0f.toByte(), 0xfc.toByte(), 0x00.toByte(), 0x11.toByte(), 0x22.toByte(), 0x33.toByte(),
            ),
            data = byteArrayOf(
                0x48.toByte(), 0x53.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x20.toByte(), 0xe5.toByte(),
                0xa4.toByte(), 0x87.toByte(), 0xe4.toByte(), 0xbb.toByte(), 0xbd.toByte(), 0x20.toByte(), 0x76.toByte(), 0x32.toByte(),
                0x20.toByte(), 0xe2.toByte(), 0x80.toByte(), 0x94.toByte(), 0x20.toByte(), 0xe6.toByte(), 0x8b.toByte(), 0xbc.toByte(),
                0xe9.toByte(), 0x9f.toByte(), 0xb3.toByte(), 0xe4.toByte(), 0xb8.toByte(), 0x8e.toByte(), 0xe6.toByte(), 0xb1.toByte(),
                0x89.toByte(), 0xe5.toByte(), 0xad.toByte(), 0x97.toByte(), 0xe6.toByte(), 0xb7.toByte(), 0xb7.toByte(), 0xe6.toByte(),
                0x8e.toByte(), 0x92.toByte(), 0x20.toByte(), 0x6f.toByte(), 0x6b.toByte(),
            ),
            ciphertext = byteArrayOf(
                0x95.toByte(), 0x31.toByte(), 0x36.toByte(), 0xad.toByte(), 0x5c.toByte(), 0xcc.toByte(), 0xf5.toByte(), 0x3e.toByte(),
                0x7a.toByte(), 0xdb.toByte(), 0x62.toByte(), 0x13.toByte(), 0x7d.toByte(), 0x06.toByte(), 0x44.toByte(), 0x6d.toByte(),
                0xe2.toByte(), 0xa4.toByte(), 0x08.toByte(), 0x5c.toByte(), 0x30.toByte(), 0x83.toByte(), 0x6f.toByte(), 0x4f.toByte(),
                0xc4.toByte(), 0xd5.toByte(), 0x8c.toByte(), 0x31.toByte(), 0x20.toByte(), 0x26.toByte(), 0xef.toByte(), 0xa4.toByte(),
                0x44.toByte(), 0x07.toByte(), 0xca.toByte(), 0x16.toByte(), 0xa6.toByte(), 0xcc.toByte(), 0x91.toByte(), 0x4e.toByte(),
                0x44.toByte(), 0xfb.toByte(), 0x9f.toByte(), 0xd4.toByte(), 0x8e.toByte(),
            ),
        ),
        CtrKatVector(
            id = "counter_near_overflow",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(),
                0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xff.toByte(), 0xfe.toByte(),
            ),
            data = byteArrayOf(
                0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(),
                0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(),
                0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(),
                0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(),
                0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(),
                0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(), 0x11.toByte(),
            ),
            ciphertext = byteArrayOf(
                0x6a.toByte(), 0xef.toByte(), 0x8c.toByte(), 0x96.toByte(), 0x7d.toByte(), 0x7c.toByte(), 0x72.toByte(), 0xd0.toByte(),
                0xc1.toByte(), 0x24.toByte(), 0xcb.toByte(), 0x9e.toByte(), 0xf3.toByte(), 0x0d.toByte(), 0x51.toByte(), 0x8c.toByte(),
                0xbd.toByte(), 0xcb.toByte(), 0xdf.toByte(), 0x91.toByte(), 0x69.toByte(), 0xb2.toByte(), 0x3a.toByte(), 0x0b.toByte(),
                0x09.toByte(), 0x3a.toByte(), 0xeb.toByte(), 0x58.toByte(), 0x96.toByte(), 0xdb.toByte(), 0x02.toByte(), 0x56.toByte(),
                0xcd.toByte(), 0x84.toByte(), 0xd1.toByte(), 0x69.toByte(), 0xb3.toByte(), 0x51.toByte(), 0x98.toByte(), 0x98.toByte(),
                0xbc.toByte(), 0x59.toByte(), 0xb3.toByte(), 0x05.toByte(), 0x83.toByte(), 0x95.toByte(), 0x31.toByte(), 0x96.toByte(),
            ),
        ),
    )

    val hmac: List<HmacKatVector> = listOf(
        HmacKatVector(
            id = "short_key_empty_data",
            key = byteArrayOf(0x0b.toByte()),
            data = byteArrayOf(),
            tag = byteArrayOf(
                0x31.toByte(), 0x68.toByte(), 0x8f.toByte(), 0x02.toByte(), 0xfa.toByte(), 0xed.toByte(), 0x8d.toByte(), 0x19.toByte(),
                0x32.toByte(), 0x5c.toByte(), 0x49.toByte(), 0x1d.toByte(), 0x8d.toByte(), 0x1a.toByte(), 0x23.toByte(), 0xe8.toByte(),
                0xbb.toByte(), 0xd6.toByte(), 0x90.toByte(), 0x0a.toByte(), 0x78.toByte(), 0xfc.toByte(), 0x25.toByte(), 0x43.toByte(),
                0x5a.toByte(), 0xbc.toByte(), 0x27.toByte(), 0x95.toByte(), 0x91.toByte(), 0x3b.toByte(), 0x7e.toByte(), 0x24.toByte(),
            ),
        ),
        HmacKatVector(
            id = "zero32_key_empty_data",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            data = byteArrayOf(),
            tag = byteArrayOf(
                0xb6.toByte(), 0x13.toByte(), 0x67.toByte(), 0x9a.toByte(), 0x08.toByte(), 0x14.toByte(), 0xd9.toByte(), 0xec.toByte(),
                0x77.toByte(), 0x2f.toByte(), 0x95.toByte(), 0xd7.toByte(), 0x78.toByte(), 0xc3.toByte(), 0x5f.toByte(), 0xc5.toByte(),
                0xff.toByte(), 0x16.toByte(), 0x97.toByte(), 0xc4.toByte(), 0x93.toByte(), 0x71.toByte(), 0x56.toByte(), 0x53.toByte(),
                0xc6.toByte(), 0xc7.toByte(), 0x12.toByte(), 0x14.toByte(), 0x42.toByte(), 0x92.toByte(), 0xc5.toByte(), 0xad.toByte(),
            ),
        ),
        HmacKatVector(
            id = "zero32_key_1byte",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            data = byteArrayOf(0x00.toByte()),
            tag = byteArrayOf(
                0x66.toByte(), 0x20.toByte(), 0xb3.toByte(), 0x1f.toByte(), 0x29.toByte(), 0x24.toByte(), 0xb8.toByte(), 0xc0.toByte(),
                0x15.toByte(), 0x47.toByte(), 0x74.toByte(), 0x5f.toByte(), 0x41.toByte(), 0x82.toByte(), 0x5d.toByte(), 0x32.toByte(),
                0x23.toByte(), 0x36.toByte(), 0xf8.toByte(), 0x3e.toByte(), 0xbb.toByte(), 0x13.toByte(), 0xd7.toByte(), 0x23.toByte(),
                0x67.toByte(), 0x87.toByte(), 0x89.toByte(), 0xd5.toByte(), 0x54.toByte(), 0xd8.toByte(), 0xa3.toByte(), 0xef.toByte(),
            ),
        ),
        HmacKatVector(
            id = "alt_key_aad16",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            data = byteArrayOf(
                0x68.toByte(), 0x73.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x5f.toByte(), 0x62.toByte(),
                0x61.toByte(), 0x63.toByte(), 0x6b.toByte(), 0x75.toByte(), 0x70.toByte(), 0x5f.toByte(), 0x76.toByte(), 0x32.toByte(),
            ),
            tag = byteArrayOf(
                0x92.toByte(), 0xe9.toByte(), 0x68.toByte(), 0xbd.toByte(), 0x60.toByte(), 0xd5.toByte(), 0x43.toByte(), 0xa1.toByte(),
                0xbd.toByte(), 0x5b.toByte(), 0xf1.toByte(), 0x77.toByte(), 0x08.toByte(), 0xd7.toByte(), 0xdd.toByte(), 0xab.toByte(),
                0x3a.toByte(), 0x68.toByte(), 0x6e.toByte(), 0x5b.toByte(), 0x47.toByte(), 0xda.toByte(), 0xb5.toByte(), 0x1d.toByte(),
                0xc2.toByte(), 0x1b.toByte(), 0x54.toByte(), 0x9f.toByte(), 0x0e.toByte(), 0x26.toByte(), 0x5d.toByte(), 0x31.toByte(),
            ),
        ),
        HmacKatVector(
            id = "long_key_short_data",
            key = byteArrayOf(
                0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(),
                0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(),
                0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(),
                0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(),
                0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(),
                0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(),
                0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(),
                0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(), 0x2b.toByte(),
            ),
            data = byteArrayOf(0x39.toByte()),
            tag = byteArrayOf(
                0x91.toByte(), 0xe8.toByte(), 0xd6.toByte(), 0x0c.toByte(), 0x3a.toByte(), 0xa2.toByte(), 0x47.toByte(), 0x29.toByte(),
                0x50.toByte(), 0x7a.toByte(), 0xa5.toByte(), 0x65.toByte(), 0xc7.toByte(), 0x0e.toByte(), 0x25.toByte(), 0xb5.toByte(),
                0x7f.toByte(), 0x95.toByte(), 0x37.toByte(), 0xd8.toByte(), 0xb3.toByte(), 0x37.toByte(), 0xd7.toByte(), 0x9f.toByte(),
                0xf2.toByte(), 0x0a.toByte(), 0xa4.toByte(), 0x12.toByte(), 0x44.toByte(), 0x9e.toByte(), 0x38.toByte(), 0x6a.toByte(),
            ),
        ),
        HmacKatVector(
            id = "pattern135_key_data",
            key = byteArrayOf(
                0x03.toByte(), 0x0a.toByte(), 0x11.toByte(), 0x18.toByte(), 0x1f.toByte(), 0x26.toByte(), 0x2d.toByte(), 0x34.toByte(),
                0x3b.toByte(), 0x42.toByte(), 0x49.toByte(), 0x50.toByte(), 0x57.toByte(), 0x5e.toByte(), 0x65.toByte(), 0x6c.toByte(),
                0x73.toByte(), 0x7a.toByte(), 0x81.toByte(), 0x88.toByte(), 0x8f.toByte(), 0x96.toByte(), 0x9d.toByte(), 0xa4.toByte(),
                0xab.toByte(), 0xb2.toByte(), 0xb9.toByte(), 0xc0.toByte(), 0xc7.toByte(), 0xce.toByte(), 0xd5.toByte(), 0xdc.toByte(),
                0xe3.toByte(), 0xea.toByte(), 0xf1.toByte(), 0xf8.toByte(), 0xff.toByte(), 0x06.toByte(), 0x0d.toByte(), 0x14.toByte(),
                0x1b.toByte(), 0x22.toByte(), 0x29.toByte(), 0x30.toByte(), 0x37.toByte(), 0x3e.toByte(), 0x45.toByte(), 0x4c.toByte(),
                0x53.toByte(), 0x5a.toByte(), 0x61.toByte(), 0x68.toByte(), 0x6f.toByte(), 0x76.toByte(), 0x7d.toByte(), 0x84.toByte(),
                0x8b.toByte(), 0x92.toByte(), 0x99.toByte(), 0xa0.toByte(), 0xa7.toByte(), 0xae.toByte(), 0xb5.toByte(), 0xbc.toByte(),
                0xc3.toByte(), 0xca.toByte(), 0xd1.toByte(), 0xd8.toByte(), 0xdf.toByte(), 0xe6.toByte(), 0xed.toByte(), 0xf4.toByte(),
                0xfb.toByte(), 0x02.toByte(), 0x09.toByte(), 0x10.toByte(), 0x17.toByte(), 0x1e.toByte(), 0x25.toByte(), 0x2c.toByte(),
                0x33.toByte(), 0x3a.toByte(), 0x41.toByte(), 0x48.toByte(), 0x4f.toByte(), 0x56.toByte(), 0x5d.toByte(), 0x64.toByte(),
                0x6b.toByte(), 0x72.toByte(), 0x79.toByte(), 0x80.toByte(), 0x87.toByte(), 0x8e.toByte(), 0x95.toByte(), 0x9c.toByte(),
                0xa3.toByte(), 0xaa.toByte(), 0xb1.toByte(), 0xb8.toByte(), 0xbf.toByte(), 0xc6.toByte(), 0xcd.toByte(), 0xd4.toByte(),
                0xdb.toByte(), 0xe2.toByte(), 0xe9.toByte(), 0xf0.toByte(), 0xf7.toByte(), 0xfe.toByte(), 0x05.toByte(), 0x0c.toByte(),
                0x13.toByte(), 0x1a.toByte(), 0x21.toByte(), 0x28.toByte(), 0x2f.toByte(), 0x36.toByte(), 0x3d.toByte(), 0x44.toByte(),
                0x4b.toByte(), 0x52.toByte(), 0x59.toByte(), 0x60.toByte(), 0x67.toByte(), 0x6e.toByte(), 0x75.toByte(), 0x7c.toByte(),
                0x83.toByte(), 0x8a.toByte(), 0x91.toByte(), 0x98.toByte(), 0x9f.toByte(), 0xa6.toByte(), 0xad.toByte(),
            ),
            data = byteArrayOf(
                0x03.toByte(), 0x0a.toByte(), 0x11.toByte(), 0x18.toByte(), 0x1f.toByte(), 0x26.toByte(), 0x2d.toByte(), 0x34.toByte(),
                0x3b.toByte(), 0x42.toByte(), 0x49.toByte(), 0x50.toByte(), 0x57.toByte(), 0x5e.toByte(), 0x65.toByte(), 0x6c.toByte(),
                0x73.toByte(), 0x7a.toByte(), 0x81.toByte(), 0x88.toByte(), 0x8f.toByte(), 0x96.toByte(), 0x9d.toByte(), 0xa4.toByte(),
                0xab.toByte(), 0xb2.toByte(), 0xb9.toByte(), 0xc0.toByte(), 0xc7.toByte(), 0xce.toByte(), 0xd5.toByte(), 0xdc.toByte(),
                0xe3.toByte(), 0xea.toByte(), 0xf1.toByte(), 0xf8.toByte(), 0xff.toByte(), 0x06.toByte(), 0x0d.toByte(), 0x14.toByte(),
                0x1b.toByte(), 0x22.toByte(), 0x29.toByte(), 0x30.toByte(), 0x37.toByte(), 0x3e.toByte(), 0x45.toByte(), 0x4c.toByte(),
                0x53.toByte(), 0x5a.toByte(), 0x61.toByte(), 0x68.toByte(), 0x6f.toByte(), 0x76.toByte(), 0x7d.toByte(), 0x84.toByte(),
                0x8b.toByte(), 0x92.toByte(), 0x99.toByte(), 0xa0.toByte(), 0xa7.toByte(), 0xae.toByte(), 0xb5.toByte(), 0xbc.toByte(),
                0xc3.toByte(), 0xca.toByte(), 0xd1.toByte(), 0xd8.toByte(), 0xdf.toByte(), 0xe6.toByte(), 0xed.toByte(), 0xf4.toByte(),
                0xfb.toByte(), 0x02.toByte(), 0x09.toByte(), 0x10.toByte(), 0x17.toByte(), 0x1e.toByte(), 0x25.toByte(), 0x2c.toByte(),
                0x33.toByte(), 0x3a.toByte(), 0x41.toByte(), 0x48.toByte(), 0x4f.toByte(), 0x56.toByte(), 0x5d.toByte(), 0x64.toByte(),
                0x6b.toByte(), 0x72.toByte(), 0x79.toByte(), 0x80.toByte(), 0x87.toByte(), 0x8e.toByte(), 0x95.toByte(), 0x9c.toByte(),
                0xa3.toByte(), 0xaa.toByte(), 0xb1.toByte(), 0xb8.toByte(), 0xbf.toByte(), 0xc6.toByte(), 0xcd.toByte(), 0xd4.toByte(),
                0xdb.toByte(), 0xe2.toByte(), 0xe9.toByte(), 0xf0.toByte(), 0xf7.toByte(), 0xfe.toByte(), 0x05.toByte(), 0x0c.toByte(),
                0x13.toByte(), 0x1a.toByte(), 0x21.toByte(), 0x28.toByte(), 0x2f.toByte(), 0x36.toByte(), 0x3d.toByte(), 0x44.toByte(),
                0x4b.toByte(), 0x52.toByte(), 0x59.toByte(), 0x60.toByte(), 0x67.toByte(), 0x6e.toByte(), 0x75.toByte(), 0x7c.toByte(),
                0x83.toByte(), 0x8a.toByte(), 0x91.toByte(), 0x98.toByte(), 0x9f.toByte(), 0xa6.toByte(), 0xad.toByte(),
            ),
            tag = byteArrayOf(
                0xb3.toByte(), 0x6a.toByte(), 0x67.toByte(), 0xcc.toByte(), 0xc5.toByte(), 0x25.toByte(), 0x72.toByte(), 0x1f.toByte(),
                0x1d.toByte(), 0xb4.toByte(), 0xd0.toByte(), 0xd8.toByte(), 0x27.toByte(), 0xb2.toByte(), 0xd4.toByte(), 0xab.toByte(),
                0x28.toByte(), 0xfe.toByte(), 0xab.toByte(), 0xa6.toByte(), 0xc1.toByte(), 0xc9.toByte(), 0xdf.toByte(), 0xe3.toByte(),
                0x30.toByte(), 0xe4.toByte(), 0x3c.toByte(), 0x41.toByte(), 0x30.toByte(), 0x1a.toByte(), 0xcf.toByte(), 0x33.toByte(),
            ),
        ),
        HmacKatVector(
            id = "utf8_data",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            data = byteArrayOf(
                0x48.toByte(), 0x53.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x20.toByte(), 0xe5.toByte(),
                0xa4.toByte(), 0x87.toByte(), 0xe4.toByte(), 0xbb.toByte(), 0xbd.toByte(), 0x20.toByte(), 0x76.toByte(), 0x32.toByte(),
                0x20.toByte(), 0xe2.toByte(), 0x80.toByte(), 0x94.toByte(), 0x20.toByte(), 0xe6.toByte(), 0x8b.toByte(), 0xbc.toByte(),
                0xe9.toByte(), 0x9f.toByte(), 0xb3.toByte(), 0xe4.toByte(), 0xb8.toByte(), 0x8e.toByte(), 0xe6.toByte(), 0xb1.toByte(),
                0x89.toByte(), 0xe5.toByte(), 0xad.toByte(), 0x97.toByte(), 0xe6.toByte(), 0xb7.toByte(), 0xb7.toByte(), 0xe6.toByte(),
                0x8e.toByte(), 0x92.toByte(), 0x20.toByte(), 0x6f.toByte(), 0x6b.toByte(),
            ),
            tag = byteArrayOf(
                0x2f.toByte(), 0xfc.toByte(), 0xd9.toByte(), 0x13.toByte(), 0x59.toByte(), 0x13.toByte(), 0xa1.toByte(), 0x4f.toByte(),
                0xc0.toByte(), 0x8f.toByte(), 0x4d.toByte(), 0xd1.toByte(), 0x26.toByte(), 0x5f.toByte(), 0xc6.toByte(), 0x7e.toByte(),
                0x2f.toByte(), 0x56.toByte(), 0x45.toByte(), 0x85.toByte(), 0x5a.toByte(), 0x96.toByte(), 0x68.toByte(), 0x4e.toByte(),
                0x10.toByte(), 0xf0.toByte(), 0xde.toByte(), 0xce.toByte(), 0xbe.toByte(), 0xc8.toByte(), 0xad.toByte(), 0x5b.toByte(),
            ),
        ),
        HmacKatVector(
            id = "etm_shape_iv_ct_lens",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            data = byteArrayOf(
                0x6a.toByte(), 0x21.toByte(), 0xf0.toByte(), 0xc3.toByte(), 0xb7.toByte(), 0xd4.toByte(), 0x8e.toByte(), 0x15.toByte(),
                0x92.toByte(), 0xa6.toByte(), 0x0f.toByte(), 0xfc.toByte(), 0x00.toByte(), 0x11.toByte(), 0x22.toByte(), 0x33.toByte(),
                0x03.toByte(), 0x0a.toByte(), 0x11.toByte(), 0x18.toByte(), 0x1f.toByte(), 0x26.toByte(), 0x2d.toByte(), 0x34.toByte(),
                0x3b.toByte(), 0x42.toByte(), 0x49.toByte(), 0x50.toByte(), 0x57.toByte(), 0x5e.toByte(), 0x65.toByte(), 0x6c.toByte(),
                0x73.toByte(), 0x7a.toByte(), 0x81.toByte(), 0x88.toByte(), 0x8f.toByte(), 0x96.toByte(), 0x9d.toByte(), 0xa4.toByte(),
                0xab.toByte(), 0xb2.toByte(), 0xb9.toByte(), 0xc0.toByte(), 0xc7.toByte(), 0xce.toByte(), 0xd5.toByte(), 0xdc.toByte(),
                0xe3.toByte(), 0xea.toByte(), 0xf1.toByte(), 0xf8.toByte(), 0xff.toByte(), 0x06.toByte(), 0x0d.toByte(), 0x14.toByte(),
                0x1b.toByte(), 0x22.toByte(), 0x29.toByte(), 0x30.toByte(), 0x37.toByte(), 0x3e.toByte(), 0x45.toByte(), 0x4c.toByte(),
                0x53.toByte(), 0x5a.toByte(), 0x61.toByte(), 0x68.toByte(), 0x6f.toByte(), 0x76.toByte(), 0x7d.toByte(), 0x84.toByte(),
                0x8b.toByte(), 0x92.toByte(), 0x99.toByte(), 0xa0.toByte(), 0xa7.toByte(), 0xae.toByte(), 0xb5.toByte(), 0xbc.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x10.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x40.toByte(),
            ),
            tag = byteArrayOf(
                0xec.toByte(), 0x19.toByte(), 0x81.toByte(), 0x1d.toByte(), 0xbc.toByte(), 0x2b.toByte(), 0xfe.toByte(), 0xb7.toByte(),
                0x6a.toByte(), 0x74.toByte(), 0x6c.toByte(), 0xbf.toByte(), 0x67.toByte(), 0x9f.toByte(), 0x90.toByte(), 0xcc.toByte(),
                0x32.toByte(), 0x68.toByte(), 0x30.toByte(), 0xec.toByte(), 0x54.toByte(), 0x17.toByte(), 0x4e.toByte(), 0x9a.toByte(),
                0xad.toByte(), 0xf5.toByte(), 0x6e.toByte(), 0xd9.toByte(), 0xce.toByte(), 0x0c.toByte(), 0xb7.toByte(), 0x3d.toByte(),
            ),
        ),
    )

    val pbkdf2: List<Pbkdf2KatVector> = listOf(
        Pbkdf2KatVector(
            id = "ascii_password_salt_c1",
            secret = byteArrayOf(0x70.toByte(), 0x61.toByte(), 0x73.toByte(), 0x73.toByte(), 0x77.toByte(), 0x6f.toByte(), 0x72.toByte(), 0x64.toByte()),
            salt = byteArrayOf(0x73.toByte(), 0x61.toByte(), 0x6c.toByte(), 0x74.toByte()),
            iterations = 1,
            outputBytes = 32,
            expected = byteArrayOf(
                0x12.toByte(), 0x0f.toByte(), 0xb6.toByte(), 0xcf.toByte(), 0xfc.toByte(), 0xf8.toByte(), 0xb3.toByte(), 0x2c.toByte(),
                0x43.toByte(), 0xe7.toByte(), 0x22.toByte(), 0x52.toByte(), 0x56.toByte(), 0xc4.toByte(), 0xf8.toByte(), 0x37.toByte(),
                0xa8.toByte(), 0x65.toByte(), 0x48.toByte(), 0xc9.toByte(), 0x2c.toByte(), 0xcc.toByte(), 0x35.toByte(), 0x48.toByte(),
                0x08.toByte(), 0x05.toByte(), 0x98.toByte(), 0x7c.toByte(), 0xb7.toByte(), 0x0b.toByte(), 0xe1.toByte(), 0x7b.toByte(),
            ),
        ),
        Pbkdf2KatVector(
            id = "ascii_password_salt_c2",
            secret = byteArrayOf(0x70.toByte(), 0x61.toByte(), 0x73.toByte(), 0x73.toByte(), 0x77.toByte(), 0x6f.toByte(), 0x72.toByte(), 0x64.toByte()),
            salt = byteArrayOf(0x73.toByte(), 0x61.toByte(), 0x6c.toByte(), 0x74.toByte()),
            iterations = 2,
            outputBytes = 32,
            expected = byteArrayOf(
                0xae.toByte(), 0x4d.toByte(), 0x0c.toByte(), 0x95.toByte(), 0xaf.toByte(), 0x6b.toByte(), 0x46.toByte(), 0xd3.toByte(),
                0x2d.toByte(), 0x0a.toByte(), 0xdf.toByte(), 0xf9.toByte(), 0x28.toByte(), 0xf0.toByte(), 0x6d.toByte(), 0xd0.toByte(),
                0x2a.toByte(), 0x30.toByte(), 0x3f.toByte(), 0x8e.toByte(), 0xf3.toByte(), 0xc2.toByte(), 0x51.toByte(), 0xdf.toByte(),
                0xd6.toByte(), 0xe2.toByte(), 0xd8.toByte(), 0x5a.toByte(), 0x95.toByte(), 0x47.toByte(), 0x4c.toByte(), 0x43.toByte(),
            ),
        ),
        Pbkdf2KatVector(
            id = "ascii_password_salt_c4096",
            secret = byteArrayOf(0x70.toByte(), 0x61.toByte(), 0x73.toByte(), 0x73.toByte(), 0x77.toByte(), 0x6f.toByte(), 0x72.toByte(), 0x64.toByte()),
            salt = byteArrayOf(0x73.toByte(), 0x61.toByte(), 0x6c.toByte(), 0x74.toByte()),
            iterations = 4096,
            outputBytes = 32,
            expected = byteArrayOf(
                0xc5.toByte(), 0xe4.toByte(), 0x78.toByte(), 0xd5.toByte(), 0x92.toByte(), 0x88.toByte(), 0xc8.toByte(), 0x41.toByte(),
                0xaa.toByte(), 0x53.toByte(), 0x0d.toByte(), 0xb6.toByte(), 0x84.toByte(), 0x5c.toByte(), 0x4c.toByte(), 0x8d.toByte(),
                0x96.toByte(), 0x28.toByte(), 0x93.toByte(), 0xa0.toByte(), 0x01.toByte(), 0xce.toByte(), 0x4e.toByte(), 0x11.toByte(),
                0xa4.toByte(), 0x96.toByte(), 0x38.toByte(), 0x73.toByte(), 0xaa.toByte(), 0x98.toByte(), 0x13.toByte(), 0x4a.toByte(),
            ),
        ),
        Pbkdf2KatVector(
            id = "empty_secret_c1000",
            secret = byteArrayOf(),
            salt = byteArrayOf(0x73.toByte(), 0x61.toByte(), 0x6c.toByte(), 0x74.toByte()),
            iterations = 1000,
            outputBytes = 32,
            expected = byteArrayOf(
                0x94.toByte(), 0xfb.toByte(), 0x56.toByte(), 0xaf.toByte(), 0x3e.toByte(), 0xa2.toByte(), 0x2e.toByte(), 0x5d.toByte(),
                0x3e.toByte(), 0xd1.toByte(), 0xb0.toByte(), 0x54.toByte(), 0x08.toByte(), 0x5b.toByte(), 0x13.toByte(), 0x6c.toByte(),
                0xa3.toByte(), 0x01.toByte(), 0xb7.toByte(), 0x5d.toByte(), 0x8b.toByte(), 0x40.toByte(), 0x6c.toByte(), 0x80.toByte(),
                0x2c.toByte(), 0x48.toByte(), 0x94.toByte(), 0x79.toByte(), 0xf2.toByte(), 0x73.toByte(), 0x87.toByte(), 0xc6.toByte(),
            ),
        ),
        Pbkdf2KatVector(
            id = "utf8_secret_c1000",
            secret = byteArrayOf(
                0xe5.toByte(), 0xae.toByte(), 0xb6.toByte(), 0xe9.toByte(), 0x95.toByte(), 0xbf.toByte(), 0xe5.toByte(), 0xaf.toByte(),
                0x86.toByte(), 0xe7.toByte(), 0xa0.toByte(), 0x81.toByte(),
            ),
            salt = byteArrayOf(0x73.toByte(), 0x61.toByte(), 0x6c.toByte(), 0x74.toByte()),
            iterations = 1000,
            outputBytes = 32,
            expected = byteArrayOf(
                0x63.toByte(), 0x3f.toByte(), 0x56.toByte(), 0x50.toByte(), 0x42.toByte(), 0xd5.toByte(), 0x99.toByte(), 0x2a.toByte(),
                0xb9.toByte(), 0xa4.toByte(), 0x2e.toByte(), 0x66.toByte(), 0x57.toByte(), 0xc1.toByte(), 0x93.toByte(), 0x77.toByte(),
                0x1a.toByte(), 0x34.toByte(), 0xf6.toByte(), 0x43.toByte(), 0x82.toByte(), 0x70.toByte(), 0xe5.toByte(), 0x3f.toByte(),
                0xf4.toByte(), 0xc8.toByte(), 0xfb.toByte(), 0xf8.toByte(), 0x3d.toByte(), 0xba.toByte(), 0xee.toByte(), 0x8e.toByte(),
            ),
        ),
        Pbkdf2KatVector(
            id = "short_output_c1000",
            secret = byteArrayOf(0x70.toByte(), 0x61.toByte(), 0x73.toByte(), 0x73.toByte(), 0x77.toByte(), 0x6f.toByte(), 0x72.toByte(), 0x64.toByte()),
            salt = byteArrayOf(0x73.toByte(), 0x61.toByte(), 0x6c.toByte(), 0x74.toByte()),
            iterations = 1000,
            outputBytes = 16,
            expected = byteArrayOf(
                0x63.toByte(), 0x2c.toByte(), 0x28.toByte(), 0x12.toByte(), 0xe4.toByte(), 0x6d.toByte(), 0x46.toByte(), 0x04.toByte(),
                0x10.toByte(), 0x2b.toByte(), 0xa7.toByte(), 0x61.toByte(), 0x8e.toByte(), 0x9d.toByte(), 0x6d.toByte(), 0x7d.toByte(),
            ),
        ),
        Pbkdf2KatVector(
            id = "salt16_recovery_c100000",
            secret = byteArrayOf(0x70.toByte(), 0x61.toByte(), 0x73.toByte(), 0x73.toByte(), 0x77.toByte(), 0x6f.toByte(), 0x72.toByte(), 0x64.toByte()),
            salt = byteArrayOf(
                0x0f.toByte(), 0x1e.toByte(), 0x2d.toByte(), 0x3c.toByte(), 0x4b.toByte(), 0x5a.toByte(), 0x69.toByte(), 0x78.toByte(),
                0x0f.toByte(), 0x1e.toByte(), 0x2d.toByte(), 0x3c.toByte(), 0x4b.toByte(), 0x5a.toByte(), 0x69.toByte(), 0x78.toByte(),
                0x0f.toByte(), 0x1e.toByte(), 0x2d.toByte(), 0x3c.toByte(), 0x4b.toByte(), 0x5a.toByte(), 0x69.toByte(), 0x78.toByte(),
                0x0f.toByte(), 0x1e.toByte(), 0x2d.toByte(), 0x3c.toByte(), 0x4b.toByte(), 0x5a.toByte(), 0x69.toByte(), 0x78.toByte(),
            ),
            iterations = 100000,
            outputBytes = 32,
            expected = byteArrayOf(
                0x2e.toByte(), 0x52.toByte(), 0xa3.toByte(), 0x87.toByte(), 0xf0.toByte(), 0x3a.toByte(), 0x04.toByte(), 0xa6.toByte(),
                0x49.toByte(), 0xe0.toByte(), 0x8f.toByte(), 0x98.toByte(), 0xc9.toByte(), 0x47.toByte(), 0x96.toByte(), 0x66.toByte(),
                0x5a.toByte(), 0x0a.toByte(), 0x2c.toByte(), 0xa0.toByte(), 0x78.toByte(), 0xfc.toByte(), 0x7d.toByte(), 0x85.toByte(),
                0x2b.toByte(), 0x86.toByte(), 0x72.toByte(), 0x75.toByte(), 0x9b.toByte(), 0x6f.toByte(), 0x23.toByte(), 0xa1.toByte(),
            ),
        ),
        Pbkdf2KatVector(
            id = "salt16_parent_c600000",
            secret = byteArrayOf(0x70.toByte(), 0x61.toByte(), 0x73.toByte(), 0x73.toByte(), 0x77.toByte(), 0x6f.toByte(), 0x72.toByte(), 0x64.toByte()),
            salt = byteArrayOf(
                0x98.toByte(), 0x7a.toByte(), 0x6b.toByte(), 0x5c.toByte(), 0x4d.toByte(), 0x3e.toByte(), 0x2f.toByte(), 0x10.toByte(),
                0x98.toByte(), 0x7a.toByte(), 0x6b.toByte(), 0x5c.toByte(), 0x4d.toByte(), 0x3e.toByte(), 0x2f.toByte(), 0x10.toByte(),
                0x98.toByte(), 0x7a.toByte(), 0x6b.toByte(), 0x5c.toByte(), 0x4d.toByte(), 0x3e.toByte(), 0x2f.toByte(), 0x10.toByte(),
                0x98.toByte(), 0x7a.toByte(), 0x6b.toByte(), 0x5c.toByte(), 0x4d.toByte(), 0x3e.toByte(), 0x2f.toByte(), 0x10.toByte(),
            ),
            iterations = 600000,
            outputBytes = 32,
            expected = byteArrayOf(
                0x79.toByte(), 0x46.toByte(), 0x7f.toByte(), 0x35.toByte(), 0xb9.toByte(), 0x78.toByte(), 0xd7.toByte(), 0xdb.toByte(),
                0xe2.toByte(), 0x06.toByte(), 0x9c.toByte(), 0xbd.toByte(), 0xc8.toByte(), 0xc0.toByte(), 0xd3.toByte(), 0x63.toByte(),
                0xdd.toByte(), 0x36.toByte(), 0x3a.toByte(), 0x1d.toByte(), 0x6a.toByte(), 0xf7.toByte(), 0xcb.toByte(), 0x6b.toByte(),
                0x95.toByte(), 0x3f.toByte(), 0x4b.toByte(), 0xa1.toByte(), 0xa7.toByte(), 0xc8.toByte(), 0x39.toByte(), 0x67.toByte(),
            ),
        ),
        Pbkdf2KatVector(
            id = "utf8_secret_c1000_out64",
            secret = byteArrayOf(
                0xe5.toByte(), 0xae.toByte(), 0xb6.toByte(), 0xe9.toByte(), 0x95.toByte(), 0xbf.toByte(), 0xe5.toByte(), 0xaf.toByte(),
                0x86.toByte(), 0xe7.toByte(), 0xa0.toByte(), 0x81.toByte(),
            ),
            salt = byteArrayOf(0x73.toByte(), 0x61.toByte(), 0x6c.toByte(), 0x74.toByte()),
            iterations = 1000,
            outputBytes = 64,
            expected = byteArrayOf(
                0x63.toByte(), 0x3f.toByte(), 0x56.toByte(), 0x50.toByte(), 0x42.toByte(), 0xd5.toByte(), 0x99.toByte(), 0x2a.toByte(),
                0xb9.toByte(), 0xa4.toByte(), 0x2e.toByte(), 0x66.toByte(), 0x57.toByte(), 0xc1.toByte(), 0x93.toByte(), 0x77.toByte(),
                0x1a.toByte(), 0x34.toByte(), 0xf6.toByte(), 0x43.toByte(), 0x82.toByte(), 0x70.toByte(), 0xe5.toByte(), 0x3f.toByte(),
                0xf4.toByte(), 0xc8.toByte(), 0xfb.toByte(), 0xf8.toByte(), 0x3d.toByte(), 0xba.toByte(), 0xee.toByte(), 0x8e.toByte(),
                0x9b.toByte(), 0x06.toByte(), 0xa7.toByte(), 0xae.toByte(), 0x50.toByte(), 0x14.toByte(), 0xd8.toByte(), 0x95.toByte(),
                0x2f.toByte(), 0x4f.toByte(), 0x64.toByte(), 0x5e.toByte(), 0x90.toByte(), 0x8b.toByte(), 0x42.toByte(), 0xaf.toByte(),
                0x3b.toByte(), 0xc4.toByte(), 0x37.toByte(), 0xb0.toByte(), 0x4a.toByte(), 0xd6.toByte(), 0x8c.toByte(), 0x7f.toByte(),
                0xa3.toByte(), 0x6b.toByte(), 0x0c.toByte(), 0xff.toByte(), 0xa8.toByte(), 0x2e.toByte(), 0x45.toByte(), 0x9f.toByte(),
            ),
        ),
    )

    val base32: List<Base32KatVector> = listOf(
        Base32KatVector(
            id = "rfc4648_1",
            input = byteArrayOf(0x66.toByte()),
            encoded = "MY",
        ),
        Base32KatVector(
            id = "rfc4648_2",
            input = byteArrayOf(0x66.toByte(), 0x6f.toByte()),
            encoded = "MZXQ",
        ),
        Base32KatVector(
            id = "rfc4648_3",
            input = byteArrayOf(0x66.toByte(), 0x6f.toByte(), 0x6f.toByte()),
            encoded = "MZXW6",
        ),
        Base32KatVector(
            id = "rfc4648_4",
            input = byteArrayOf(0x66.toByte(), 0x6f.toByte(), 0x6f.toByte(), 0x62.toByte()),
            encoded = "MZXW6YQ",
        ),
        Base32KatVector(
            id = "rfc4648_5",
            input = byteArrayOf(0x66.toByte(), 0x6f.toByte(), 0x6f.toByte(), 0x62.toByte(), 0x61.toByte()),
            encoded = "MZXW6YTB",
        ),
        Base32KatVector(
            id = "rfc4648_6",
            input = byteArrayOf(0x66.toByte(), 0x6f.toByte(), 0x6f.toByte(), 0x62.toByte(), 0x61.toByte(), 0x72.toByte()),
            encoded = "MZXW6YTBOI",
        ),
        Base32KatVector(
            id = "zeros12_recovery_shape",
            input = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            encoded = "AAAAAAAAAAAAAAAAAAAA",
        ),
        Base32KatVector(
            id = "fixed12_recovery_shape",
            input = byteArrayOf(
                0x01.toByte(), 0x23.toByte(), 0x45.toByte(), 0x67.toByte(), 0x89.toByte(), 0xab.toByte(), 0xcd.toByte(), 0xef.toByte(),
                0x01.toByte(), 0x23.toByte(), 0x45.toByte(), 0x67.toByte(),
            ),
            encoded = "AERUKZ4JVPG66AJDIVTQ",
        ),
    )
}
