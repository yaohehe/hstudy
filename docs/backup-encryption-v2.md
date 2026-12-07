# 备份加密（信封 v2）

适用范围：`导出备份文件` / `从文件导入备份` 两个入口（家长设置 → 数据备份与恢复）。
实现位置：`composeApp/src/commonMain/kotlin/com/hstudy/app/security/` 与
`composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/BackupHelper.kt`。

## 要解决的问题

v3.3.4 及之前的导出流程把**整份数据库**读出来，base64 塞进 JSON 直接分享
（`hstudy_backup.json`）。里面含任务标题、错题正文与解析、打卡备注、审批描述、积分流水。
这些内容会被带进聊天工具、邮件、网盘和对方的设备，而孩子数据一旦出门就收不回来。

同时存在第二条与导出无关的路径：`android:allowBackup="true"` 会把整个 `filesDir`
（包括那份未加密的本地快照 `hstudy_backup.db`）和 DataStore 一并交给云备份 / `adb backup`。

本项工作封住这两条：**出门的信封加密**，**系统备份通道关闭**。

## 明确的边界（不是疏漏，是设计）

- **只封「出门的信封」**。设备上的 `filesDir/hstudy_backup.db` 仍是明文 SQLite，
  因为 `restore()` 的"就地替换实时库"依赖它。本机数据靠应用沙箱与 `allowBackup=false` 保护，
  不靠加密。
- **不做前向保密**：备份口令就是家长密码或恢复码，一旦泄露，该文件即可被解开。
- **不引入新依赖**：数据加密用 AES-256-CTR + HMAC-SHA256（encrypt-then-MAC），密钥派生用
  PBKDF2-HMAC-SHA256。Android 全部走 JDK（`javax.crypto`）；iOS 走 CommonCrypto 的
  **两个公共符号**：单块 `CCCrypt`（ECB 模式，仅当块伪随机函数用）与 `CCHmac`。
  两者都沿用现有 `hstudyIosBridge.def` 的 cinterop 通道，不经 CryptoKit / Swift 桥。
  计数器组装与 ETM 都在 common Kotlin 里，所以双端跑的是同一份算法代码。
  （历史上这里一度是 AES-256-GCM：iOS 上调用能过、结果与 OpenSSL 不一致，而那些流式 AEAD
  约定在 Windows 开发机上无从证伪。改判过程见 handoff §46-§47。）

## 信封格式

```
{
  "type": "hstudy_db_backup",
  "version": 2,
  "cipher": "AES-256-CTR+HMAC-SHA256",
  "kdf": "PBKDF2-HMAC-SHA256",
  "data": { "iv": "...", "ct": "...", "tag": "..." },
  "wrap": [
    { "scheme": "password", "iterations": 600000, "salt": "...", "iv": "...", "ct": "...", "tag": "..." },
    { "scheme": "recovery", "iterations": 100000, "salt": "...", "iv": "...", "ct": "...", "tag": "..." }
  ]
}
```

- 每次导出生成 **64 字节随机 DEK**，前 32B 做 CTR 加密、后 32B 做 HMAC 认证，两段互不复用
  （同一密钥既加密又认证是经典事故源）。**DEK 不从任何口令派生。**
- 每个 wrap 槽用各自的 KEK（`PBKDF2(口令, 槽盐, 槽迭代次数, 64)`，同样切成 enc||mac 两段）
  把同一个 DEK 再封一次。
- `iv` 是 16 字节，同时充当 CTR 的首个计数器块；`tag` 是 32 字节 HMAC-SHA256。
- 未设置家长密码时只有 `recovery` 单槽——导出不会强迫用户先设密码。

### 为什么是双槽

应用只存家长密码的**摘要**（PBKDF2-SHA256 / 600k / 随机盐，见 `UserPreferences` 与
`ParentPasswordHasher`），拿不到明文。所以：

- 导出时**现场询问家长密码**（复用现有家长门样式）；
- 恢复码每次导出现场生成，**只显示一次、不写库、不进日志**，界面上也不提供复制到剪贴板——
  目的就是让它落在纸上而不是留在剪贴板历史里；
- 忘记家长密码时用恢复码解开；日后改了家长密码，只需重新包裹 DEK，不必重加密整库。

### 为什么没有 `kid` 指纹字段

任何"不喂口令就能判定口令对错"的数据都是一个快速口令校验预言机：攻击者拿到信封后可以先用
一次哈希而不是 600k 次迭代来试口令，KDF 的强度就白付了。槽位的选择由 `scheme` 名单完成，
正确性由 HMAC 完成。

### MAC 输入绑定（ETM）

每个 MAC 覆盖：`encKey || iv || be32(len(aad)) || aad || be32(len(ct)) || ct`，其中 AAD 为

- wrap 槽：`hstudy-backup:v2:wrap:<序号>:<scheme>:<iterations>:<salt>:<iv>`
- 数据块：`hstudy-backup:v2:data:<data.iv>`

由此：把 password 槽的密文搬到 recovery 槽、替换 `data.iv`、翻转密文任意 1 bit，MAC 都会失败；
两个长度前缀保证 aad/ct 的字段边界唯一（裸拼接会让 `(aad=AB, ct=C)` 与 `(aad=A, ct=BC)` 算出同一 tag）。

`encKey` 也在 MAC 输入里，这是红测逼出来的设计改进而非多余保险：纯 encrypt-then-MAC 只认证密文，
**不认证"用哪把密钥解"**。若 encKey 与 macKey 被拆错来源，验签会通过而 CTR 解出垃圾明文，错误要一路
漂到 SQLite 校验器才炸，现场毫无信息量。绑定后任何密钥不匹配统一表现为 `null`。

两个必须记住的顺序/归因事实：

1. **先验 MAC、后解 CTR**。CTR 只是 XOR，先解密就等于把未认证明文留在内存里——这是把 ETM 写反的
   经典方式。
2. 拦住"把 `iterations` 从 600000 调成 1 来加速爆破"的真实机制是 **KEK 随 `iterations` 变化**
   （它是 PBKDF2 的输入），MAC 输入里再写一遍只是冗余第二层。日后精简 MAC 输入时别把防线记错地方。
   `swappingWrapSlotsIsRejectedByAadBinding` 一例经变异检验确认非空跑（把 MAC 输入换成常量串后，
   恰好该例变红）。

失败措辞刻意统一：能区分"口令错"和"文件被改"就等于给出一个离线校验 oracle。

## 恢复码

12 字节 CSPRNG → RFC 4648 base32（无填充）= 20 字符，约 96 bit 熵。界面按 5 字符分组显示。
输入侧做归一（大小写、空格、横线、全角空格、不间断空格），并在还原成生成时的规范拼写后才参与
KDF——**家长密码不做归一**，大小写和空格是凭据本身的一部分。

## 旧版 v1 明文信封

v3.3.4 已发布，用户手上可能已有 v1 文件，因此 v1 **继续可读**：导入成功后界面提示
"这是旧版未加密备份，建议重新导出一份加密备份"。写路径不再产出 v1。

## 系统备份通道

`AndroidManifest.xml` 的 `android:allowBackup` 改为 `false`，并由
`BackupPrivacyManifestTest` 断言锁住——这条路径与信封无关，只测信封的测试全绿也挡不住有人
把它改回 `true`。

**用户可感知的代价**：换机时系统不再自动恢复本应用数据，需手动用导出的加密备份迁移。
发布说明必须写明这一条。

## 验证状态

- 向量来源：known-answer 全部由 `scripts/gen_backup_crypto_kat.mjs`（Node v24 / OpenSSL）生成，
  **不得凭记忆默写**——本任务里一个默写的 NIST tag 就是错的。背书链有三条独立关系：
  ECB 首例由 NIST SP 800-38D §C.3 Case 14（明文全零 ⇒ 密文即首个密钥流块）反推；
  CTR 由脚本自己从 ECB 拼出的计数器与 Node 原生 `aes-256-ctr` 逐字节对撞（含计数器近回绕用例）；
  HMAC 与 PBKDF2 的 c=1 定义式互校。
- Android/JVM：496 例通过，其中原语 25、信封 17、接线 8、manifest 1。
- **iOS/Kotlin/Native：已证实。** CI run 47855814037（head `bd4b09b`）第一次让 commonTest 在
  Kotlin/Native 上真正执行：489 例跑完、42 例失败，**`com.hstudy.app.security` 无一失败**——
  即单块 AES、HMAC、PBKDF2 与整个 ETM 信封在 CommonCrypto 与 JVM/OpenSSL 之间逐字节一致。
  这一步的存在本身是修正：此前 iOS 腿只编译不测试，"iOS 已验证"没有证据支撑。
- 其余 42 例 iOS 失败是**从未被测过的历史测试**在环境假设上现形（读仓库相对路径、需要 app 数据
  目录），由 `scripts/ios_test_ratchet.py` 棘轮管理：新增失败阻塞、白名单里有测试转绿也阻塞
  （名单只许变短）、结果目录缺失同样阻塞。它们是"未测"，不是"已知良好"。
