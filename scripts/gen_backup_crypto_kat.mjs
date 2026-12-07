// AES-256-ECB / AES-256-CTR / HMAC-SHA256 / PBKDF2-HMAC-SHA256 / Base32 known-answer 向量生成器（P0-2）。
//
// 教义：known-answer 向量必须由「被信任的实现」产出，绝不能由模型默写。上一轮凭记忆写的
// NIST 锚点 530f5af77571585333ba08580cf22a68 是错的，本机 Node/OpenSSL 复现的发布值是
// 530f8afbc74536b9a963b4f1c4cb738b —— 这条记录就是本脚本存在的理由。
//
// 为什么不再有 GCM：CI 的 iosSimulatorArm64Test 实测 CommonCrypto 的 GCM 约定与我假设不符
// （见 handoff §46）。新方案把 CTR 组装下沉到 common Kotlin，平台侧只需两个最朴素的公共调用
// （单块 AES-ECB 与 CCHmac），因此必须在这里把「ECB→CTR 的计数器约定」先证明与 OpenSSL 一致。
//
// 背书链（每条都在脚本内断言，对不上就非零退出，不允许静默产出向量）：
//   1) AES-256-ECB —— 锚定已验证的 NIST SP 800-38D §C.3 Case 14：该用例明文全零，
//      故密文即首个密钥流块 = E(K, J0+1)，J0 = 0^96||00000001，
//      所以 E(0^256, 0^96||00000002) 必须等于 cea7403d4d606b6e074ec5d3baf39d18。
//      这把新原语挂到了发布值上，而不是挂到我的记忆上。
//   2) AES-256-CTR —— 用本脚本**自己从 ECB 拼出来的计数器**（与 Kotlin 实现同一算法）
//      去对撞 Node 原生 aes-256-ctr。不一致就说明计数器递增/字节序约定与 OpenSSL 不同，
//      必须在写 Kotlin 之前先修正，而不是留给 CI 去发现。
//   3) HMAC-SHA256 —— 与 PBKDF2 的 c=1 定义式互校：PBKDF2(secret,salt,1) == HMAC(secret, salt||00000001)。
//      PBKDF2 在 iOS/K/N 上已实测全绿（handoff §46），所以这条关系同时把 HMAC 绑到已证通路。
//   4) PBKDF2 / Base32 段落与上一版逐字节保持同源（iOS 上已全绿，不做无谓 churn）。
//
// 再生成（在本仓库根目录）：
//   node scripts/gen_backup_crypto_kat.mjs
// 产物：composeApp/src/commonTest/kotlin/com/hstudy/app/security/BackupCryptoKatVectors.kt

import { createCipheriv, pbkdf2Sync, createHmac } from "node:crypto";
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

const ZERO32 = Buffer.alloc(32, 0);
const hexKey = (pattern) => fromHex(pattern.repeat(4)); // 8 字节模式 -> 32B key
const KEY_ALT = hexKey("6b3f1e77d0a24c95");
const IV16_ALT = fromHex("6a21f0c3b7d48e1592a60ffc00112233");
const pattern = (len) => Buffer.from(Array.from({ length: len }, (_, i) => (i * 7 + 3) & 0xff));
const PT_TEXT = Buffer.from("HStudy 备份 v2 — 拼音与汉字混排 ok", "utf8");

// ---------- 1) AES-256-ECB 单块 ----------
function ecbEncryptBlock(key, block) {
  if (key.length !== 32) fail(`ecb key length ${key.length} != 32`);
  if (block.length !== 16) fail(`ecb block length ${block.length} != 16`);
  const e = createCipheriv("aes-256-ecb", key, null);
  e.setAutoPadding(false);
  const out = Buffer.concat([e.update(block), e.final()]);
  if (out.length !== 16) fail(`ecb output length ${out.length} != 16`);
  return out;
}

// NIST 锚点（由已验证的 GCM Case 14 反推，见文件头背书链 1）。
{
  const j0plus1 = Buffer.concat([Buffer.alloc(12, 0), Buffer.from([0, 0, 0, 2])]);
  const got = hex(ecbEncryptBlock(ZERO32, j0plus1));
  if (got !== "cea7403d4d606b6e074ec5d3baf39d18") {
    fail(`NIST-derived ECB anchor mismatch: ${got}`);
  }
}

const ECB_CASES = [
  { id: "nist_derived_zero_key_counter2", key: ZERO32, block: Buffer.concat([Buffer.alloc(12, 0), Buffer.from([0, 0, 0, 2])]) },
  { id: "zero_key_zero_block", key: ZERO32, block: Buffer.alloc(16, 0) },
  { id: "alt_key_zero_block", key: KEY_ALT, block: Buffer.alloc(16, 0) },
  { id: "alt_key_pattern_block", key: KEY_ALT, block: pattern(16) },
  { id: "zero_key_ones_block", key: ZERO32, block: Buffer.alloc(16, 0xff) },
  { id: "mixed_key_utf8ish_block", key: hexKey("0102030405060708"), block: Buffer.from("hstudy-ecb-blk16", "utf8") },
];

const ecbVectors = ECB_CASES.map((c) => ({ ...c, out: ecbEncryptBlock(c.key, c.block) }));

// ---------- 2) AES-256-CTR ----------
// 自己从 ECB 拼出 CTR：keystream_i = E(K, counterBlock + i)，ct = pt XOR keystream。
// 计数器按 16B 大端整数递增 —— 这正是本项目 common Kotlin 要实现的约定。
function ctrFromEcb(key, iv16, data) {
  const out = Buffer.alloc(data.length);
  const counter = Buffer.from(iv16);
  for (let offset = 0; offset < data.length; offset += 16) {
    const ks = ecbEncryptBlock(key, counter);
    const n = Math.min(16, data.length - offset);
    for (let i = 0; i < n; i++) out[offset + i] = data[offset + i] ^ ks[i];
    for (let b = 15; b >= 0; b--) {
      counter[b] = (counter[b] + 1) & 0xff;
      if (counter[b] !== 0) break;
    }
  }
  return out;
}

function ctrNative(key, iv16, data) {
  const e = createCipheriv("aes-256-ctr", key, iv16);
  return Buffer.concat([e.update(data), e.final()]);
}

const CTR_CASES = [
  { id: "empty", key: ZERO32, iv: Buffer.alloc(16, 0), data: Buffer.alloc(0) },
  { id: "byte1", key: ZERO32, iv: Buffer.alloc(16, 0), data: Buffer.from([0xa5]) },
  { id: "block15_partial", key: ZERO32, iv: Buffer.alloc(16, 0), data: Buffer.alloc(15, 0x5a) },
  { id: "block16_exact", key: ZERO32, iv: Buffer.alloc(16, 0), data: Buffer.alloc(16, 0x3c) },
  { id: "block17_two_blocks", key: KEY_ALT, iv: IV16_ALT, data: Buffer.alloc(17, 0x00) },
  { id: "pattern64", key: KEY_ALT, iv: IV16_ALT, data: pattern(64) },
  { id: "pattern273_multiblock", key: hexKey("f0e1d2c3b4a59687"), iv: fromHex("00112233445566778899aabbccddeeff"), data: pattern(273) },
  { id: "utf8_mixed", key: KEY_ALT, iv: IV16_ALT, data: PT_TEXT },
  // 计数器回绕边界：从 0xff 满块起步，验证进位链（写错进位方向是最隐蔽的一类 bug）。
  { id: "counter_near_overflow", key: ZERO32, iv: Buffer.concat([Buffer.alloc(15, 0xff), Buffer.from([0xfe])]), data: Buffer.alloc(48, 0x11) },
];

const ctrVectors = CTR_CASES.map((c) => {
  const mine = ctrFromEcb(c.key, c.iv, c.data);
  const native = ctrNative(c.key, c.iv, c.data);
  if (!mine.equals(native)) {
    fail(`${c.id}: hand-rolled CTR != OpenSSL aes-256-ctr (counter convention mismatch)`);
  }
  if (mine.length !== c.data.length) fail(`${c.id}: ctr output length drift`);
  return { ...c, ct: mine };
});

// ---------- 3) HMAC-SHA256 ----------
function hmacSha256(key, data) {
  return createHmac("sha256", key).update(data).digest();
}

const HMAC_CASES = [
  // 不用空密钥：Android 的 javax.crypto.spec.SecretKeySpec 拒绝空 key（IllegalArgumentException），
  // 而本设计的 MAC 密钥恒为 32B。保留空 data 用例，因为「无明文」是 CTR/ETM 的真实边界。
  { id: "short_key_empty_data", key: Buffer.from([0x0b]), data: Buffer.alloc(0) },
  { id: "zero32_key_empty_data", key: ZERO32, data: Buffer.alloc(0) },
  { id: "zero32_key_1byte", key: ZERO32, data: Buffer.from([0x00]) },
  { id: "alt_key_aad16", key: KEY_ALT, data: Buffer.from("hstudy_backup_v2", "utf8") },
  { id: "long_key_short_data", key: Buffer.alloc(64, 0x2b), data: Buffer.from("9", "utf8") },
  { id: "pattern135_key_data", key: pattern(135), data: pattern(135) },
  { id: "utf8_data", key: KEY_ALT, data: PT_TEXT },
  { id: "etm_shape_iv_ct_lens", key: KEY_ALT, data: Buffer.concat([IV16_ALT, pattern(64), Buffer.from([0, 0, 0, 16, 0, 0, 0, 64])]) },
];

const hmacVectors = HMAC_CASES.map((c) => {
  const tag = hmacSha256(c.key, c.data);
  if (tag.length !== 32) fail(`${c.id}: hmac tag length ${tag.length} != 32`);
  return { ...c, tag };
});

// HMAC 必须与「分组 + 长度后缀」的 ETM 输入构造无关（那是 common 侧的事），
// 这里只保证同一 (key,data) 双端逐字节一致。另外把背书链 3 的关系固定下来：
// 下面在 PBKDF2 段落里已用 c=1 定义式与 HMAC 互校。

// ---------- 4) PBKDF2-HMAC-SHA256（与上一版同源，iOS 已全绿）----------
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

// 背书链 3：c=1 时 PBKDF2 就是 HMAC(secret, salt||00000001)，不借 pbkdf2 入口独立算。
{
  const c = PBKDF2_CASES[0];
  const manual = hmacSha256(c.secret, Buffer.concat([c.salt, Buffer.from([0, 0, 0, 1])]));
  if (hex(manual) !== hex(pbkdf2Vectors[0].dk)) fail("c=1 PBKDF2 disagrees with raw HMAC chain");
}

// 64 字节派生输出：ETM 需要 enc||mac 两段，故额外留一条 out=64 的向量。
{
  const c = { id: "utf8_secret_c1000_out64", secret: Buffer.from("家长密码", "utf8"), salt: Buffer.from("salt", "utf8"), iter: 1000, out: 64 };
  const dk = pbkdf2Sync(c.secret, c.salt, c.iter, c.out, "sha256");
  if (dk.length !== 64) fail("64B PBKDF2 length");
  if (hex(dk.subarray(0, 32)) !== hex(pbkdf2Vectors[4].dk)) fail("64B PBKDF2 first half must equal the 32B case");
  pbkdf2Vectors.push({ ...c, dk });
}

// ---------- 5) Base32（RFC 4648，无填充；与上一版同源）----------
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
  ...RFC4648_TABLE.map(([input, expected], i) => ({ id: `rfc4648_${i + 1}`, data: Buffer.from(input, "utf8"), encoded: expected })),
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
${ecbVectors.map((v) => `        EcbKatVector(
            id = "${v.id}",
            key = ${bytesLiteral(v.key)},
            block = ${bytesLiteral(v.block)},
            expected = ${bytesLiteral(v.out)},
        ),`).join("\n")}
    )

    val ctr: List<CtrKatVector> = listOf(
${ctrVectors.map((v) => `        CtrKatVector(
            id = "${v.id}",
            key = ${bytesLiteral(v.key)},
            iv = ${bytesLiteral(v.iv)},
            data = ${bytesLiteral(v.data)},
            ciphertext = ${bytesLiteral(v.ct)},
        ),`).join("\n")}
    )

    val hmac: List<HmacKatVector> = listOf(
${hmacVectors.map((v) => `        HmacKatVector(
            id = "${v.id}",
            key = ${bytesLiteral(v.key)},
            data = ${bytesLiteral(v.data)},
            tag = ${bytesLiteral(v.tag)},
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
mkdirSync(dirname(outPath), { recursive: true });  // recursive: 目录已存在时是幂等的
writeFileSync(outPath, kotlin, "utf8");
console.log("wrote " + OUT_REL);
console.log("ecb=" + ecbVectors.length + " ctr=" + ctrVectors.length + " hmac=" + hmacVectors.length +
  " pbkdf2=" + pbkdf2Vectors.length + " base32=" + base32Vectors.length);
console.log("anchor ecb(counter2)=" + hex(ecbVectors[0].out));
console.log("KAT-GEN-OK");
