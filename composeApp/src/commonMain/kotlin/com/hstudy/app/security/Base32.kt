package com.hstudy.app.security

/**
 * RFC 4648 base32（无填充、大写），用于恢复码：12 字节 CSPRNG → 20 字符（≥96 bit）。
 * 纯 Kotlin 实现，双端同一份代码，向量见 commonTest 的 BackupCryptoKatVectors.base32。
 */
internal object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /** 反向表：仅大写与数字（decode 先 normalize）；非法字符为 -1。 */
    private val VALUES: IntArray = IntArray(128) { -1 }.also { table ->
        for (index in ALPHABET.indices) {
            table[ALPHABET[index].code] = index
        }
        // 视觉易混字符不做替换：0/O、1/I 归一会让两个不同的恢复码等价。
    }

    fun encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val builder = StringBuilder((data.size * 8 + 4) / 5)
        var bits = 0
        var buffered = 0
        for (byte in data) {
            buffered = (buffered shl 8) or (byte.toInt() and 0xff)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                builder.append(ALPHABET[(buffered shr bits) and 0x1f])
            }
        }
        if (bits > 0) {
            builder.append(ALPHABET[(buffered shl (5 - bits)) and 0x1f])
        }
        return builder.toString()
    }

    /** 用户输入侧归一：大小写、空格、横线（含全角空格与不间断空格）一律剔除。 */
    fun normalize(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                ' ', '-', '\t', '\u00a0', '\u3000' -> Unit
                else -> append(ch.uppercaseChar())
            }
        }
    }

    /**
     * 严格解码：先 [normalize]，字符必须全部落在字母表内，且结果重新编码后与输入完全一致。
     * 这条「重编码等值」检查同时挡掉三类输入：长度非规范（如 1/3/6 mod 8，[encode] 永不产出）、
     * 尾部未使用比特非零、带填充符 `=`。返回 null 表示不是合法 base32，
     * 调用方据此提示「恢复码格式不正确」，不回显原文。
     */
    fun decode(input: String): ByteArray? {
        val text = normalize(input)
        if (text.isEmpty()) return ByteArray(0)
        val out = ByteArray(text.length * 5 / 8)
        var bits = 0
        var buffered = 0
        var written = 0
        for (ch in text) {
            val code = if (ch.code < 128) VALUES[ch.code] else -1
            if (code < 0) return null
            buffered = (buffered shl 5) or code
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out[written++] = ((buffered shr bits) and 0xff).toByte()
            }
        }
        return out.takeIf { written == out.size && encode(it) == text }
    }
}
