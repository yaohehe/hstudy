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
- **不引入新依赖**：AES-GCM 与 PBKDF2 在 Android 走 JDK（`javax.crypto`），在 iOS 走
  CommonCrypto（沿用现有 `hstudyIosBridge.def` 的 cinterop 通道，不经 CryptoKit / Swift 桥）。

## 信封格式

```
{
  "type": "hstudy_db_backup",
  "version": 2,
  "cipher": "AES-256-GCM",
  "kdf": "PBKDF2-HMAC-SHA256",
  "data": { "iv": "...", "ct": "...", "tag": "..." },
  "wrap": [
    { "scheme": "password", "iterations": 600000, "salt": "...", "iv": "...", "ct": "...", "tag": "..." },
    { "scheme": "recovery", "iterations": 100000, "salt": "...", "iv": "...", "ct": "...", "tag": "..." }
  ]
}
```

- 每次导出生成 32 字节随机 **DEK**，用它加密数据库字节。**DEK 不从任何口令派生。**
- 每个 wrap 槽用各自的 KEK（`PBKDF2(口令, 槽盐, 槽迭代次数)`）把同一个 DEK 再加密一次。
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
正确性由 GCM tag 完成。

### AAD 绑定

- wrap 槽：`hstudy-backup:v2:wrap:<序号>:<scheme>:<iterations>:<salt>:<iv>`
- 数据块：`hstudy-backup:v2:data:<data.iv>`

由此，把 password 槽的密文搬到 recovery 槽、把 `iterations` 从 600000 改成 1 来加速爆破、
或替换 `data.iv`，都会在认证阶段失败。失败措辞刻意统一：能区分"口令错"和"文件被改"
就等于给出一个校验 oracle。

归因要说准，别把防线记错地方：**拦住"下调迭代次数"的真实机制是 KEK 本身随 `iterations` 变化**
（它是 PBKDF2 的输入），AAD 里再写一遍 `iterations` 只是冗余的第二层。若日后有人精简 AAD 而以为
保护仍在，那是错的——真正的保护在 KDF 输入里。`swappingWrapSlotsIsRejectedByAadBinding` 一例
经变异检验确认非空跑（把 AAD 换成常量串后，恰好该例变红）。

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

- 密码原语：Android 侧以 OpenSSL 生成的 known-answer 向量在 JVM 实测通过
  （`BackupCryptoTest`，向量由 `scripts/gen_backup_crypto_kat.mjs` 生成，含 NIST SP 800-38D
  Case 13/14 锚点断言）。向量**必须由实现生成**，不得凭记忆默写。
- 信封契约：17 例，覆盖双槽往返、错口令、篡改、槽位对调、迭代下调、v1 兼容、恢复码噪声、
  明文与口令不得出现在信封文本里。
- 接线：8 例（导出产物不可读、导入必须过口令、解密成功但校验器拒绝时仍不得安装）。
- **iOS 腿尚未证实**：本机是 Windows，无 Kotlin/Native 工具链，且 `iosMain` 此前没有任何
  NSData 字节转换先例可参照。`BackupCrypto.ios.kt` 与 `.def` 里的 CommonCrypto 调用只能由
  macOS CI 用同一批 KAT 证实或证伪。所有失败分支都返回 nil，不会静默产出错误密文。
