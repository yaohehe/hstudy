// GENERATED FILE — DO NOT EDIT BY HAND.
//
// 生成器：scripts/gen_backup_crypto_kat.mjs
// 再生成（仓库根目录，Node.js）：node scripts/gen_backup_crypto_kat.mjs
// 工具链：Node v24.15.0（OpenSSL 3.5.5）
//
// 来源与可信度：
// - AES-256-GCM 与 PBKDF2-HMAC-SHA256 向量由 node:crypto（OpenSSL 实现）产出，脚本内已做解密回验；
//   id 以 "n13"/"n14" 打头的是 NIST SP 800-38D §C.3 Case 13/14 的发布值，脚本对不上锚点就非零退出。
// - 其余 GCM 条目是全零/固定常量的 OpenSSL 推导值，用途是「Android(JVM) 与 iOS(CommonCrypto) 必须
//   与 OpenSSL 逐字节相等」，不冒充 NIST 发布向量。
// - base32 条目对齐 RFC 4648 §10 示例（脚本用位运算独立实现并断言公开表），另加 12B→20 字符的恢复码形态。
// - 全部输入为常量（无 CSPRNG），重跑逐字节复现。
//
// 覆盖：空明文、1/15/16/17/32/64B 明文、UTF-8 混排明文、无 AAD/13/16/32B AAD、全零与非常量 key/iv、
// PBKDF2 迭代 1/2/1000/100000/600000、输出 16B/32B、空口令与非 ASCII 口令。

package com.hstudy.app.security

internal class GcmKatVector(
    val id: String,
    val key: ByteArray,
    val iv: ByteArray,
    val aad: ByteArray,
    val plaintext: ByteArray,
    val ciphertext: ByteArray,
    val tag: ByteArray,
    val nistPublished: Boolean,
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
    val gcm: List<GcmKatVector> = listOf(
        GcmKatVector(
            id = "n13_empty_key_iv_zero",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            aad = byteArrayOf(),
            plaintext = byteArrayOf(),
            ciphertext = byteArrayOf(),
            tag = byteArrayOf(
                0x53.toByte(), 0x0f.toByte(), 0x8a.toByte(), 0xfb.toByte(), 0xc7.toByte(), 0x45.toByte(), 0x36.toByte(), 0xb9.toByte(),
                0xa9.toByte(), 0x63.toByte(), 0xb4.toByte(), 0xf1.toByte(), 0xc4.toByte(), 0xcb.toByte(), 0x73.toByte(), 0x8b.toByte(),
            ),
            nistPublished = true,
        ),
        GcmKatVector(
            id = "n14_pt16_zero_no_aad",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            aad = byteArrayOf(),
            plaintext = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            ciphertext = byteArrayOf(
                0xce.toByte(), 0xa7.toByte(), 0x40.toByte(), 0x3d.toByte(), 0x4d.toByte(), 0x60.toByte(), 0x6b.toByte(), 0x6e.toByte(),
                0x07.toByte(), 0x4e.toByte(), 0xc5.toByte(), 0xd3.toByte(), 0xba.toByte(), 0xf3.toByte(), 0x9d.toByte(), 0x18.toByte(),
            ),
            tag = byteArrayOf(
                0xd0.toByte(), 0xd1.toByte(), 0xc8.toByte(), 0xa7.toByte(), 0x99.toByte(), 0x99.toByte(), 0x6b.toByte(), 0xf0.toByte(),
                0x26.toByte(), 0x5b.toByte(), 0x98.toByte(), 0xb5.toByte(), 0xd4.toByte(), 0x8a.toByte(), 0xb9.toByte(), 0x19.toByte(),
            ),
            nistPublished = true,
        ),
        GcmKatVector(
            id = "pt1_zero_no_aad",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            aad = byteArrayOf(),
            plaintext = byteArrayOf(0x00.toByte()),
            ciphertext = byteArrayOf(0xce.toByte()),
            tag = byteArrayOf(
                0x33.toByte(), 0xae.toByte(), 0x4b.toByte(), 0x7d.toByte(), 0xa7.toByte(), 0x27.toByte(), 0x9a.toByte(), 0x65.toByte(),
                0x7b.toByte(), 0xb2.toByte(), 0x90.toByte(), 0x76.toByte(), 0xa0.toByte(), 0x94.toByte(), 0xd4.toByte(), 0x3e.toByte(),
            ),
            nistPublished = false,
        ),
        GcmKatVector(
            id = "pt15_zero_no_aad",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            aad = byteArrayOf(),
            plaintext = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            ciphertext = byteArrayOf(
                0xce.toByte(), 0xa7.toByte(), 0x40.toByte(), 0x3d.toByte(), 0x4d.toByte(), 0x60.toByte(), 0x6b.toByte(), 0x6e.toByte(),
                0x07.toByte(), 0x4e.toByte(), 0xc5.toByte(), 0xd3.toByte(), 0xba.toByte(), 0xf3.toByte(), 0x9d.toByte(),
            ),
            tag = byteArrayOf(
                0x0f.toByte(), 0xdf.toByte(), 0x35.toByte(), 0xe1.toByte(), 0x42.toByte(), 0x8b.toByte(), 0x68.toByte(), 0xaf.toByte(),
                0xfe.toByte(), 0x4a.toByte(), 0xe4.toByte(), 0xe9.toByte(), 0x49.toByte(), 0x38.toByte(), 0x1c.toByte(), 0x4e.toByte(),
            ),
            nistPublished = false,
        ),
        GcmKatVector(
            id = "pt17_zero_no_aad",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            aad = byteArrayOf(),
            plaintext = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(),
            ),
            ciphertext = byteArrayOf(
                0xce.toByte(), 0xa7.toByte(), 0x40.toByte(), 0x3d.toByte(), 0x4d.toByte(), 0x60.toByte(), 0x6b.toByte(), 0x6e.toByte(),
                0x07.toByte(), 0x4e.toByte(), 0xc5.toByte(), 0xd3.toByte(), 0xba.toByte(), 0xf3.toByte(), 0x9d.toByte(), 0x18.toByte(),
                0x72.toByte(),
            ),
            tag = byteArrayOf(
                0xb9.toByte(), 0x49.toByte(), 0x1b.toByte(), 0x96.toByte(), 0xac.toByte(), 0x77.toByte(), 0x39.toByte(), 0xad.toByte(),
                0x52.toByte(), 0x6d.toByte(), 0x5d.toByte(), 0x09.toByte(), 0x85.toByte(), 0x0e.toByte(), 0xb4.toByte(), 0xe6.toByte(),
            ),
            nistPublished = false,
        ),
        GcmKatVector(
            id = "pt64_pattern_no_aad",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            aad = byteArrayOf(),
            plaintext = byteArrayOf(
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
                0xcd.toByte(), 0xad.toByte(), 0x51.toByte(), 0x25.toByte(), 0x52.toByte(), 0x46.toByte(), 0x46.toByte(), 0x5a.toByte(),
                0x3c.toByte(), 0x0c.toByte(), 0x8c.toByte(), 0x83.toByte(), 0xed.toByte(), 0xad.toByte(), 0xf8.toByte(), 0x74.toByte(),
                0x01.toByte(), 0x1a.toByte(), 0x82.toByte(), 0x42.toByte(), 0xb8.toByte(), 0x30.toByte(), 0xb7.toByte(), 0xd0.toByte(),
                0x7a.toByte(), 0x10.toByte(), 0x4c.toByte(), 0x4e.toByte(), 0xb2.toByte(), 0xc8.toByte(), 0xe0.toByte(), 0x52.toByte(),
                0x3e.toByte(), 0xa0.toByte(), 0x40.toByte(), 0xd0.toByte(), 0xb2.toByte(), 0x4c.toByte(), 0xec.toByte(), 0x6f.toByte(),
                0x5a.toByte(), 0xca.toByte(), 0x70.toByte(), 0x14.toByte(), 0x70.toByte(), 0x32.toByte(), 0x73.toByte(), 0xbb.toByte(),
                0x14.toByte(), 0x1b.toByte(), 0xaa.toByte(), 0x89.toByte(), 0xee.toByte(), 0xcd.toByte(), 0x02.toByte(), 0xb4.toByte(),
                0xea.toByte(), 0xee.toByte(), 0x84.toByte(), 0x43.toByte(), 0x0c.toByte(), 0xa2.toByte(), 0x8f.toByte(), 0xa3.toByte(),
            ),
            tag = byteArrayOf(
                0x9a.toByte(), 0x16.toByte(), 0xd4.toByte(), 0x09.toByte(), 0x36.toByte(), 0x15.toByte(), 0x83.toByte(), 0x7f.toByte(),
                0x3b.toByte(), 0x10.toByte(), 0x4d.toByte(), 0xea.toByte(), 0x89.toByte(), 0x6f.toByte(), 0xdc.toByte(), 0x50.toByte(),
            ),
            nistPublished = false,
        ),
        GcmKatVector(
            id = "empty_pt_with_aad16",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            aad = byteArrayOf(
                0x68.toByte(), 0x73.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x5f.toByte(), 0x62.toByte(),
                0x61.toByte(), 0x63.toByte(), 0x6b.toByte(), 0x75.toByte(), 0x70.toByte(), 0x5f.toByte(), 0x76.toByte(), 0x32.toByte(),
            ),
            plaintext = byteArrayOf(),
            ciphertext = byteArrayOf(),
            tag = byteArrayOf(
                0x63.toByte(), 0x3b.toByte(), 0xff.toByte(), 0x25.toByte(), 0x0c.toByte(), 0x24.toByte(), 0x60.toByte(), 0x3f.toByte(),
                0x43.toByte(), 0xa3.toByte(), 0xa9.toByte(), 0xed.toByte(), 0xe6.toByte(), 0x0f.toByte(), 0x66.toByte(), 0x80.toByte(),
            ),
            nistPublished = false,
        ),
        GcmKatVector(
            id = "pt16_zero_aad16",
            key = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            aad = byteArrayOf(
                0x68.toByte(), 0x73.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x5f.toByte(), 0x62.toByte(),
                0x61.toByte(), 0x63.toByte(), 0x6b.toByte(), 0x75.toByte(), 0x70.toByte(), 0x5f.toByte(), 0x76.toByte(), 0x32.toByte(),
            ),
            plaintext = byteArrayOf(
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
                0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(),
            ),
            ciphertext = byteArrayOf(
                0xce.toByte(), 0xa7.toByte(), 0x40.toByte(), 0x3d.toByte(), 0x4d.toByte(), 0x60.toByte(), 0x6b.toByte(), 0x6e.toByte(),
                0x07.toByte(), 0x4e.toByte(), 0xc5.toByte(), 0xd3.toByte(), 0xba.toByte(), 0xf3.toByte(), 0x9d.toByte(), 0x18.toByte(),
            ),
            tag = byteArrayOf(
                0xba.toByte(), 0x78.toByte(), 0xa6.toByte(), 0xbc.toByte(), 0x4c.toByte(), 0xcb.toByte(), 0xb8.toByte(), 0x19.toByte(),
                0x72.toByte(), 0xdd.toByte(), 0x68.toByte(), 0x37.toByte(), 0x0b.toByte(), 0x03.toByte(), 0x61.toByte(), 0x24.toByte(),
            ),
            nistPublished = false,
        ),
        GcmKatVector(
            id = "pt64_pattern_aad13",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            iv = byteArrayOf(
                0x6a.toByte(), 0x21.toByte(), 0xf0.toByte(), 0xc3.toByte(), 0xb7.toByte(), 0xd4.toByte(), 0x8e.toByte(), 0x15.toByte(),
                0x92.toByte(), 0xa6.toByte(), 0x0f.toByte(), 0xfc.toByte(),
            ),
            aad = byteArrayOf(
                0x68.toByte(), 0x73.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x5f.toByte(), 0x76.toByte(),
                0x32.toByte(), 0x5f.toByte(), 0x73.toByte(), 0x6c.toByte(), 0x6f.toByte(),
            ),
            plaintext = byteArrayOf(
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
                0xc5.toByte(), 0x45.toByte(), 0x5b.toByte(), 0x69.toByte(), 0x5e.toByte(), 0x6e.toByte(), 0x56.toByte(), 0x05.toByte(),
                0x91.toByte(), 0x01.toByte(), 0x7f.toByte(), 0xf6.toByte(), 0xd3.toByte(), 0x0a.toByte(), 0x49.toByte(), 0x3f.toByte(),
                0x0b.toByte(), 0x54.toByte(), 0x26.toByte(), 0x21.toByte(), 0xbb.toByte(), 0x82.toByte(), 0xba.toByte(), 0x51.toByte(),
                0x52.toByte(), 0x85.toByte(), 0x82.toByte(), 0x22.toByte(), 0x26.toByte(), 0x4e.toByte(), 0xc5.toByte(), 0x98.toByte(),
                0xfc.toByte(), 0x64.toByte(), 0xec.toByte(), 0x61.toByte(), 0x50.toByte(), 0xf9.toByte(), 0x10.toByte(), 0x99.toByte(),
                0xba.toByte(), 0x7a.toByte(), 0x2c.toByte(), 0x33.toByte(), 0x43.toByte(), 0x3b.toByte(), 0xe3.toByte(), 0x14.toByte(),
                0x5d.toByte(), 0x18.toByte(), 0x3b.toByte(), 0x7d.toByte(), 0x8d.toByte(), 0xb5.toByte(), 0x9c.toByte(), 0x7b.toByte(),
                0xda.toByte(), 0xbf.toByte(), 0x85.toByte(), 0x72.toByte(), 0xe6.toByte(), 0xa9.toByte(), 0xa0.toByte(), 0x75.toByte(),
            ),
            tag = byteArrayOf(
                0x13.toByte(), 0xbe.toByte(), 0x30.toByte(), 0xe3.toByte(), 0x15.toByte(), 0x24.toByte(), 0x7b.toByte(), 0x3e.toByte(),
                0x6d.toByte(), 0x99.toByte(), 0x44.toByte(), 0x4e.toByte(), 0xd2.toByte(), 0x2b.toByte(), 0xc6.toByte(), 0x9e.toByte(),
            ),
            nistPublished = false,
        ),
        GcmKatVector(
            id = "pt32_pattern_aad32",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            iv = byteArrayOf(
                0x6a.toByte(), 0x21.toByte(), 0xf0.toByte(), 0xc3.toByte(), 0xb7.toByte(), 0xd4.toByte(), 0x8e.toByte(), 0x15.toByte(),
                0x92.toByte(), 0xa6.toByte(), 0x0f.toByte(), 0xfc.toByte(),
            ),
            aad = byteArrayOf(
                0x68.toByte(), 0x73.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x5f.toByte(), 0x76.toByte(),
                0x32.toByte(), 0x5f.toByte(), 0x77.toByte(), 0x72.toByte(), 0x61.toByte(), 0x70.toByte(), 0x5f.toByte(), 0x72.toByte(),
                0x65.toByte(), 0x63.toByte(), 0x6f.toByte(), 0x76.toByte(), 0x65.toByte(), 0x72.toByte(), 0x79.toByte(), 0x5f.toByte(),
                0x6b.toByte(), 0x69.toByte(), 0x64.toByte(), 0x5f.toByte(), 0x61.toByte(), 0x61.toByte(), 0x61.toByte(),
            ),
            plaintext = byteArrayOf(
                0x03.toByte(), 0x0a.toByte(), 0x11.toByte(), 0x18.toByte(), 0x1f.toByte(), 0x26.toByte(), 0x2d.toByte(), 0x34.toByte(),
                0x3b.toByte(), 0x42.toByte(), 0x49.toByte(), 0x50.toByte(), 0x57.toByte(), 0x5e.toByte(), 0x65.toByte(), 0x6c.toByte(),
                0x73.toByte(), 0x7a.toByte(), 0x81.toByte(), 0x88.toByte(), 0x8f.toByte(), 0x96.toByte(), 0x9d.toByte(), 0xa4.toByte(),
                0xab.toByte(), 0xb2.toByte(), 0xb9.toByte(), 0xc0.toByte(), 0xc7.toByte(), 0xce.toByte(), 0xd5.toByte(), 0xdc.toByte(),
            ),
            ciphertext = byteArrayOf(
                0xc5.toByte(), 0x45.toByte(), 0x5b.toByte(), 0x69.toByte(), 0x5e.toByte(), 0x6e.toByte(), 0x56.toByte(), 0x05.toByte(),
                0x91.toByte(), 0x01.toByte(), 0x7f.toByte(), 0xf6.toByte(), 0xd3.toByte(), 0x0a.toByte(), 0x49.toByte(), 0x3f.toByte(),
                0x0b.toByte(), 0x54.toByte(), 0x26.toByte(), 0x21.toByte(), 0xbb.toByte(), 0x82.toByte(), 0xba.toByte(), 0x51.toByte(),
                0x52.toByte(), 0x85.toByte(), 0x82.toByte(), 0x22.toByte(), 0x26.toByte(), 0x4e.toByte(), 0xc5.toByte(), 0x98.toByte(),
            ),
            tag = byteArrayOf(
                0xe6.toByte(), 0xa1.toByte(), 0x1d.toByte(), 0x63.toByte(), 0x59.toByte(), 0x4d.toByte(), 0x12.toByte(), 0xa6.toByte(),
                0xcd.toByte(), 0x7b.toByte(), 0xdc.toByte(), 0xa9.toByte(), 0x46.toByte(), 0x90.toByte(), 0x21.toByte(), 0x4f.toByte(),
            ),
            nistPublished = false,
        ),
        GcmKatVector(
            id = "pt_utf8_mixed_aad16",
            key = byteArrayOf(
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
                0x6b.toByte(), 0x3f.toByte(), 0x1e.toByte(), 0x77.toByte(), 0xd0.toByte(), 0xa2.toByte(), 0x4c.toByte(), 0x95.toByte(),
            ),
            iv = byteArrayOf(
                0x6a.toByte(), 0x21.toByte(), 0xf0.toByte(), 0xc3.toByte(), 0xb7.toByte(), 0xd4.toByte(), 0x8e.toByte(), 0x15.toByte(),
                0x92.toByte(), 0xa6.toByte(), 0x0f.toByte(), 0xfc.toByte(),
            ),
            aad = byteArrayOf(
                0x68.toByte(), 0x73.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x5f.toByte(), 0x62.toByte(),
                0x61.toByte(), 0x63.toByte(), 0x6b.toByte(), 0x75.toByte(), 0x70.toByte(), 0x5f.toByte(), 0x76.toByte(), 0x32.toByte(),
            ),
            plaintext = byteArrayOf(
                0x48.toByte(), 0x53.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x20.toByte(), 0xe5.toByte(),
                0xa4.toByte(), 0x87.toByte(), 0xe4.toByte(), 0xbb.toByte(), 0xbd.toByte(), 0x20.toByte(), 0x76.toByte(), 0x32.toByte(),
                0x20.toByte(), 0xe2.toByte(), 0x80.toByte(), 0x94.toByte(), 0x20.toByte(), 0xe6.toByte(), 0x8b.toByte(), 0xbc.toByte(),
                0xe9.toByte(), 0x9f.toByte(), 0xb3.toByte(), 0xe4.toByte(), 0xb8.toByte(), 0x8e.toByte(), 0xe6.toByte(), 0xb1.toByte(),
                0x89.toByte(), 0xe5.toByte(), 0xad.toByte(), 0x97.toByte(), 0xe6.toByte(), 0xb7.toByte(), 0xb7.toByte(), 0xe6.toByte(),
                0x8e.toByte(), 0x92.toByte(), 0x20.toByte(), 0x6f.toByte(), 0x6b.toByte(),
            ),
            ciphertext = byteArrayOf(
                0x8e.toByte(), 0x1c.toByte(), 0x3e.toByte(), 0x04.toByte(), 0x25.toByte(), 0x31.toByte(), 0x5b.toByte(), 0xd4.toByte(),
                0x0e.toByte(), 0xc4.toByte(), 0xd2.toByte(), 0x1d.toByte(), 0x39.toByte(), 0x74.toByte(), 0x5a.toByte(), 0x61.toByte(),
                0x58.toByte(), 0xcc.toByte(), 0x27.toByte(), 0x3d.toByte(), 0x14.toByte(), 0xf2.toByte(), 0xac.toByte(), 0x49.toByte(),
                0x10.toByte(), 0xa8.toByte(), 0x88.toByte(), 0x06.toByte(), 0x59.toByte(), 0x0e.toByte(), 0xf6.toByte(), 0xf5.toByte(),
                0x96.toByte(), 0x6b.toByte(), 0xb0.toByte(), 0x0e.toByte(), 0x49.toByte(), 0x48.toByte(), 0xaa.toByte(), 0x6b.toByte(),
                0x2f.toByte(), 0xca.toByte(), 0x25.toByte(), 0x6c.toByte(), 0x1f.toByte(),
            ),
            tag = byteArrayOf(
                0xe3.toByte(), 0xbe.toByte(), 0x52.toByte(), 0x34.toByte(), 0x39.toByte(), 0xde.toByte(), 0xf8.toByte(), 0xb7.toByte(),
                0x40.toByte(), 0x00.toByte(), 0xb9.toByte(), 0x74.toByte(), 0x9a.toByte(), 0xcb.toByte(), 0x80.toByte(), 0x0d.toByte(),
            ),
            nistPublished = false,
        ),
        GcmKatVector(
            id = "pt1_pattern_key_iv_aad",
            key = byteArrayOf(
                0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte(), 0x06.toByte(), 0x07.toByte(), 0x08.toByte(),
                0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte(), 0x06.toByte(), 0x07.toByte(), 0x08.toByte(),
                0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte(), 0x06.toByte(), 0x07.toByte(), 0x08.toByte(),
                0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte(), 0x06.toByte(), 0x07.toByte(), 0x08.toByte(),
            ),
            iv = byteArrayOf(
                0x00.toByte(), 0x01.toByte(), 0x02.toByte(), 0x03.toByte(), 0x04.toByte(), 0x05.toByte(), 0x06.toByte(), 0x07.toByte(),
                0x08.toByte(), 0x09.toByte(), 0x0a.toByte(), 0x0b.toByte(),
            ),
            aad = byteArrayOf(
                0x68.toByte(), 0x73.toByte(), 0x74.toByte(), 0x75.toByte(), 0x64.toByte(), 0x79.toByte(), 0x5f.toByte(), 0x62.toByte(),
                0x61.toByte(), 0x63.toByte(), 0x6b.toByte(), 0x75.toByte(), 0x70.toByte(), 0x5f.toByte(), 0x76.toByte(), 0x32.toByte(),
            ),
            plaintext = byteArrayOf(0xa5.toByte()),
            ciphertext = byteArrayOf(0xcb.toByte()),
            tag = byteArrayOf(
                0x15.toByte(), 0x2c.toByte(), 0x7c.toByte(), 0xcd.toByte(), 0x25.toByte(), 0xc6.toByte(), 0x38.toByte(), 0xa8.toByte(),
                0xfa.toByte(), 0xfe.toByte(), 0xd6.toByte(), 0xd4.toByte(), 0xfe.toByte(), 0x27.toByte(), 0xb6.toByte(), 0x80.toByte(),
            ),
            nistPublished = false,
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
