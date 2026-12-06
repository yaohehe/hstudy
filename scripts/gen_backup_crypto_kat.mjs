// AES-256-GCM / PBKDF2-HMAC-SHA256 / Base32 known-answer 向量生成器（P0-2 Step 1）。
//
// 教义：known-answer 向量必须由「被信任的实现」产出，绝不能由模型默写。上一轮凭记忆写的
// NIST 锚点 530f5af77571585333ba08580cf22a68 是错的，本机 Node/OpenSSL 复现的发布值是
// 530f8afbc74536b9a963b4f1c4cb738b —— 这条记录就是本脚本存在的理由。
//
// 背书链：
//   - AES-256-GCM 与 PBKDF2-HMAC-SHA256 取自 node:crypto（OpenSSL 实现）。
//   - 只用「全零 / 固定常量」输入，重跑必然逐字节复现，避免随机常量污染 diff。
//   - 自检锚点（对不上就直接非零退出，不允许静默改向量）：
//       * NIST SP 800-38D §C.3 Case 13（K=0^256, IV=0^96, P=∅, A=∅）
//       * NIST SP 800-38D §C.3 Case 14（K=0^256, IV=0^96, P=0^128, A=∅）
//       * RFC 4648 §10 的 "f"/"fo"/"foo"/"foob"/"fooba"/"foobar" base32 例
//     其余条目只声明「OpenSSL 推导、用于双端等值校验」，不冒充 NIST 发布值。
//   - 每条 GCM 向量生成后立即用 node:crypto 解密回验，并断言 getAuthTag() 在 final() 之后取
//     （否则 Node 抛 ERR_CRYPTO_INVALID_STATE）。
//
// 再生成（在本仓库根目录）：
//   node scripts/gen_backup_crypto_kat.mjs
// 产物：composeApp/src/commonTest/kotlin/com/hstudy/app/security/BackupCryptoKatVectors.kt

import { createCipheriv, createDecipheriv, createHmac, pbkdf2Sync } from "node:crypto";
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const OUT_REL = "composeApp/src/commonTest/kotlin/com/hstudy/app/security/BackupCryptoKatVectors.kt";
const hex = (buf) => Buffer.from(buf).toString("hex");
const fromHex = (s) => Buffer.from(s, "hex");

function fail(msg) {
  console.error("KAT-GEN-FAIL: " + msg);
  process.exit(1);
}

// ---------- AES-256-GCM ----------
// iv 固定 12B、tag 固定 16B（与信封 v2 设计一致）。
function gcmEncrypt(key, iv, aad, plaintext) {
  const e = createCipheriv("aes-256-gcm", key, iv);
  if (aad.length > 0) e.setAAD(aad);
  const ct = Buffer.concat([e.update(plaintext), e.final()]);
  const tag = e.getAuthTag(); // 必须在 final() 之后
  return { ct, tag };
}

function gcmDecrypt(key, iv, aad, ct, tag) {
  const d = createDecipheriv("aes-256-gcm", key, iv);
  if (aad.length > 0) d.setAAD(aad);
  d.setAuthTag(tag);
  return Buffer.concat([d.update(ct), d.final()]);
}

const ZERO32 = Buffer.alloc(32, 0);
const ZERO12 = Buffer.alloc(12, 0);
const hexKey = (pattern) => fromHex(pattern.repeat(4)); // 32B from an 8-byte pattern
const KEY_ALT = hexKey("6b3f1e77d0a24c95");
const IV_ALT = fromHex("6a21f0c3b7d48e1592a60ffc");
const AAD16 = Buffer.from("hstudy_backup_v2", "utf8");
const AAD13 = Buffer.from("hstudy_v2_slotA", "utf8").subarray(0, 13);
const AAD32 = Buffer.from("hstudy_v2_wrap_recovery_kid_aaa", "utf8").subarray(0, 32);
const PT_TEXT = Buffer.from("HStudy 备份 v2 — 拼音与汉字混排 ok", "utf8");
const pattern = (len) => Buffer.from(Array.from({ length: len }, (_, i) => (i * 7 + 3) & 0xff));

const GCM_CASES = [
  { id: "n13_empty_key_iv_zero", key: ZERO32, iv: ZERO12, aad: Buffer.alloc(0), pt: Buffer.alloc(0), nist: true },
  { id: "n14_pt16_zero_no_aad", key: ZERO32, iv: ZERO12, aad: Buffer.alloc(0), pt: Buffer.alloc(16), nist: true },
  { id: "pt1_zero_no_aad", key: ZERO32, iv: ZERO12, aad: Buffer.alloc(0), pt: Buffer.alloc(1) },
  { id: "pt15_zero_no_aad", key: ZERO32, iv: ZERO12, aad: Buffer.alloc(0), pt: Buffer.alloc(15) },
  { id: "pt17_zero_no_aad", key: ZERO32, iv: ZERO12, aad: Buffer.alloc(0), pt: Buffer.alloc(17) },
  { id: "pt64_pattern_no_aad", key: ZERO32, iv: ZERO12, aad: Buffer.alloc(0), pt: pattern(64) },
  { id: "empty_pt_with_aad16", key: ZERO32, iv: ZERO12, aad: AAD16, pt: Buffer.alloc(0) },
  { id: "pt16_zero_aad16", key: ZERO32, iv: ZERO12, aad: AAD16, pt: Buffer.alloc(16) },
  { id: "pt64_pattern_aad13", key: KEY_ALT, iv: IV_ALT, aad: AAD13, pt: pattern(64) },
  { id: "pt32_pattern_aad32", key: KEY_ALT, iv: IV_ALT, aad: AAD32, pt: pattern(32) },
  { id: "pt_utf8_mixed_aad16", key: KEY_ALT, iv: IV_ALT, aad: AAD16, pt: PT_TEXT },
  { id: "pt1_pattern_key_iv_aad", key: hexKey("0102030405060708"), iv: fromHex("000102030405060708090a0b"), aad: AAD16, pt: Buffer.from([0xa5]) },
];

// NIST 锚点：SP 800-38D §C.3 Case 13/14 的发布值。
const NIST_ANCHORS = {
  n13_empty_key_iv_zero: { tag: "530f8afbc74536b9a963b4f1c4cb738b" },
  n14_pt16_zero_no_aad: { ct: "cea7403d4d606b6e074ec5d3baf39d18", tag: "d0d1c8a799996bf0265b98b5d48ab919" },
};

const gcmVectors = [];
for (const c of GCM_CASES) {
  if (c.key.length !== 32 || c.iv.length !== 12) fail(`${c.id}: bad key/iv length`);
  const { ct, tag } = gcmEncrypt(c.key, c.iv, c.aad, c.pt);
  if (ct.length !== c.pt.length) fail(`${c.id}: ct length != pt length`);
  if (tag.length !== 16) fail(`${c.id}: tag length != 16`);
  const back = gcmDecrypt(c.key, c.iv, c.aad, ct, tag);
  if (!back.equals(c.pt)) fail(`${c.id}: round-trip mismatch`);
  const anchor = NIST_ANCHORS[c.id];
  if (anchor) {
    if (anchor.ct && anchor.ct !== hex(ct)) fail(`${c.id}: ct ${hex(ct)} != published ${anchor.ct}`);
    if (anchor.tag !== hex(tag)) fail(`${c.id}: tag ${hex(tag)} != published ${anchor.tag}`);
  }
  gcmVectors.push({ id: c.id, key: c.key, iv: c.iv, aad: c.aad, pt: c.pt, ct, tag, nist: !!anchor });
}

// 负例证据：同 key/iv、pt 相同但 AAD 不同（串槽重放与 iter 篡改的机制原型）必须解不开。
{
  const base = gcmVectors.find((v) => v.id === "pt16_zero_aad16");
  let tampered = null;
  try {
    tampered = gcmDecrypt(base.key, base.iv, AAD13, base.ct, base.tag);
  } catch (err) {
    tampered = null;
  }
  if (tampered !== null) fail("AAD mismatch unexpectedly decrypted");
}

// ---------- PBKDF2-HMAC-SHA256 ----------
const PBKDF2_CASES = [
  { id: "ascii_password_salt_c1", secret: Buffer.from("password", "utf8"), salt: Buffer.from("salt", "utf8"), iter: 1, out: 32 },
  { id: "ascii_password_salt_c2", secret: Buffer.from("password", "utf8"), salt: Buffer.from("salt", "utf8"), iter: 2, out: 32 },
  { id: "ascii_password_salt_c4096", secret: Buffer.from("password", "utf8"), salt: Buffer.from("salt", "utf8"), iter: 4096, out: 32 },
  { id: "empty_secret_c1000", secret: Buffer.alloc(0), salt: Buffer.from("salt", "utf8"), iter: 1000, out: 32 },
  { id: "utf8_secret_c1000", secret: Buffer.from("家长密码", "utf8"), salt: Buffer.from("salt", "utf8"), iter: 1000, out: 32 },
  { id: "short_output_c1000", secret: Buffer.from("password", "utf8"), salt: Buffer.from("salt", "utf8"), iter: 1000, out: 16 },
  { id: "salt16_recovery_c100000", secret: Buffer.from("password", "utf8"), salt: hexKey("0f1e2d3c4b5a6978"), iter: 100_000, out: 32 },
  { id: "salt16_parent_c600000", secret: Buffer.from("password", "utf8"), salt: hexKey("987a6b5c4d3e2f10"), iter: 600_000, out: 32 },
];

const pbkdf2Vectors = PBKDF2_CASES.map((c) => {
  const dk = pbkdf2Sync(c.secret, c.salt, c.iter, c.out, "sha256");
  if (dk.length !== c.out) fail(`${c.id}: dk length`);
  return { ...c, dk };
});

// 独立复核 c=1 的一条：T = HMAC-SHA256(secret, salt || 00000001)，不借 pbkdf2 入口。
{
  const c = PBKDF2_CASES[0];
  const manual = createHmac("sha256", c.secret).update(Buffer.concat([c.salt, Buffer.from([0, 0, 0, 1])])).digest();
  if (hex(manual) !== hex(pbkdf2Vectors[0].dk)) fail("c=1 PBKDF2 disagrees with raw HMAC chain");
}

// ---------- Base32（RFC 4648，无填充）----------
const B32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
function base32(data) {
  let bits = 0, value = 0, out = "";
  for (const byte of data) {
    value = (value << 8) | byte;
    bits += 8;
    while (bits >= 5) {
      out += B32_ALPHABET[(value >>> (bits - 5)) & 31];
      bits -= 5;
    }
  }
  if (bits > 0) out += B32_ALPHABET[(value << (5 - bits)) & 31];
  return out;
}

const RFC4648_TABLE = [
  ["f", "MY"], ["fo", "MZXQ"], ["foo", "MZXW6"], ["foob", "MZXW6YQ"],
  ["fooba", "MZXW6YTB"], ["foobar", "MZXW6YTBOI"],
];
for (const [input, expected] of RFC4648_TABLE) {
  const got = base32(Buffer.from(input, "utf8"));
  if (got !== expected) fail(`RFC 4648 base32 "${input}" -> ${got}, expected ${expected}`);
}
{
  const zero12 = base32(Buffer.alloc(12));
  if (zero12 !== "AAAAAAAAAAAAAAAAAAAA") fail(`12 zero bytes -> ${zero12}, expected 20 A`);
}
const RECOVERY_SAMPLE = Buffer.from("0123456789abcdef0123456789abcdef".slice(0, 24), "hex");
const base32Vectors = [
  ...RFC4648_TABLE.map(([input, expected], i) => ({
    id: `rfc4648_${i + 1}`,
    data: Buffer.from(input, "utf8"),
    encoded: expected,
  })),
  { id: "zeros12_recovery_shape", data: Buffer.alloc(12), encoded: base32(Buffer.alloc(12)) },
  { id: "fixed12_recovery_shape", data: RECOVERY_SAMPLE, encoded: base32(RECOVERY_SAMPLE) },
];

// ---------- 输出 Kotlin ----------
const bytesLiteral = (buf) => {
  if (buf.length === 0) return "byteArrayOf()";
  const items = Array.from(buf, (b) => `0x${b.toString(16).padStart(2, "0")}.toByte()`);
  if (items.length <= 8) return "byteArrayOf(" + items.join(", ") + ")";
  const lines = [];
  for (let i = 0; i < items.length; i += 8) lines.push("                " + items.slice(i, i + 8).join(", ") + ",");
  return "byteArrayOf(\n" + lines.join("\n") + "\n            )";
};

// 刻意不写时间戳：产物必须逐字节可复现，重跑只应产生空 diff。生成时刻记在 .verify-v334/p0-2/plan.md 账本里。
const kotlin = `// GENERATED FILE — DO NOT EDIT BY HAND.
//
// 生成器：scripts/gen_backup_crypto_kat.mjs
// 再生成（仓库根目录，Node.js）：node scripts/gen_backup_crypto_kat.mjs
// 工具链：Node ${process.version}（OpenSSL ${process.versions.openssl}）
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
${gcmVectors.map((v) => `        GcmKatVector(
            id = "${v.id}",
            key = ${bytesLiteral(v.key)},
            iv = ${bytesLiteral(v.iv)},
            aad = ${bytesLiteral(v.aad)},
            plaintext = ${bytesLiteral(v.pt)},
            ciphertext = ${bytesLiteral(v.ct)},
            tag = ${bytesLiteral(v.tag)},
            nistPublished = ${v.nist ? "true" : "false"},
        ),`).join("\n")}
    )

    val pbkdf2: List<Pbkdf2KatVector> = listOf(
${pbkdf2Vectors.map((v) => `        Pbkdf2KatVector(
            id = "${v.id}",
            secret = ${bytesLiteral(v.secret)},
            salt = ${bytesLiteral(v.salt)},
            iterations = ${v.iter},
            outputBytes = ${v.out},
            expected = ${bytesLiteral(v.dk)},
        ),`).join("\n")}
    )

    val base32: List<Base32KatVector> = listOf(
${base32Vectors.map((v) => `        Base32KatVector(
            id = "${v.id}",
            input = ${bytesLiteral(v.data)},
            encoded = "${v.encoded}",
        ),`).join("\n")}
    )
}
`;

const repoRoot = join(dirname(fileURLToPath(import.meta.url)), "..");
const outPath = join(repoRoot, OUT_REL);
mkdirSync(dirname(outPath), { recursive: true });
writeFileSync(outPath, kotlin, "utf8");
console.log("wrote " + OUT_REL);
console.log("gcm=" + gcmVectors.length + " pbkdf2=" + pbkdf2Vectors.length + " base32=" + base32Vectors.length);
console.log("anchor n13 tag=" + hex(gcmVectors[0].tag));
console.log("anchor n14 ct=" + hex(gcmVectors[1].ct) + " tag=" + hex(gcmVectors[1].tag));
console.log("KAT-GEN-OK");
