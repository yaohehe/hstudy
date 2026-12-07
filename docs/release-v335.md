# HStudy v3.3.5 发布说明（草稿，未发布）

> **状态**：未发布。本文件是发布准备的一部分，随版本戳（3.3.5 / 30305）一并提交；tag、GitHub Release、Firebase Test Lab 证据与站点 changelog **均未执行**，需要明确授权后才会进行。
> 功能与 iOS 证据已由 PR #10 于 2026-12-07 合并为 `ae3f6d5`（14 个提交，+3815/-107）。

## 备份加密（信封 v2）

- 导出不再把整份数据库 base64 塞进 JSON：每次导出生成随机 DEK，用 AES-256-GCM 加密后分别以 PBKDF2(家长口令, 600k) 与 PBKDF2(恢复码, 100k) 各包裹一次。
- DEK 不由任何秘密派生，因此改口令只重新包裹，忘记口令仍有恢复码这条路。
- AAD 绑定槽位序号、方案、salt 与 iv，槽位互换与 iv 替换都会认证失败；不设 `kid` 字段，因为任何不经 KDF 判口令的字段都是快速破解预言机。
- 应用只保存口令摘要，导出时当场要求输入口令；恢复码必须在分享面板打开前抄下来——封存与分享是刻意分开的两次调用。
- 恢复码输入会做规范化（大小写、空格、连字符），家长口令**不**规范化，因为大小写与空格本身就是凭据。
- v1 明文信封继续可读：导入成功后界面提示重新导出。

## 关闭系统备份通道

- Android `allowBackup=false`：设备到设备与云端自动恢复不再携带明文快照与 DataStore。这是与信封无关的另一条泄漏路径，本版本一并关闭。
- **用户可见影响**：换新手机不再自动恢复数据，需在旧机导出备份、在新机导入。README 中英文均已写明。

## iOS 证据：从「只编译」到「真执行」

- 新增 `:composeApp:iosSimulatorArm64Test`（宿主二进制，不需要启动模拟器）。没有这一步，CI 的 iOS 腿只编译，密码学 known-answer 向量在 CommonCrypto 上从未执行过。
- 新增棘轮 `scripts/ios_test_ratchet.py` + `scripts/ios_known_failures.txt`：新增失败阻塞、白名单里的测试转绿也阻塞（名单只许变短）、结果目录缺失同样阻塞。
- 模拟器 smoke 改为三态：断言失败或真崩 = FAIL 且红；全程没拿到 PID 且无 App 输出 = SKIP 且绿但明示未证明；装上、启动并存活 = PASS。SKIP 不再复用 PASS 文案，判定写入 step summary。
- 本版本证据（run `47935193693`，head `34b9652`，job `147033856559`）：`489 executed, 42 failed, 42 allowlisted` → 棘轮 OK；`host_pid=52993 launched=1 method=pgrep-x`、`terminate_ok=1`、`app still ALIVE after 95s`、`SMOKE_RESULT=PASS`。

## 42 条 K/N 失败的分类结论

全部按各自 JUnit 失败消息定性，**没有一条是真实的 iOS 产品缺陷**：

| 组 | 数量 | 原因 |
| --- | --- | --- |
| A | 12 | 仓库相对路径（AndroidManifest.xml / README.md / schemas / Kotlin 源码）在 K/N 测试二进制的工作目录下解析不到 |
| B | 25 | K/N 测试宿主没有 app 容器，DataStore/OkioStorage 拿不到绝对路径 |
| C | 4 | 断言不可移植：`assertEquals(listOf(...), SnapshotStateList)` 在 K/N 上不按内容判等（内容完全一致） |
| D | 1 | 测试辅助函数依赖 JVM lambda 的 `toString()`（`$$Lambda$`），K/N 上 14 个函数/计算型成员泄漏进静态字段集合 |

B 组是最大的未测量面：番茄结算、奖励 CAS、语言偏好与统计开关**从未在 iOS 上执行过**。A 组意味着这些源码/清单断言只在 Android/JVM 上跑。详见 `scripts/ios_known_failures.txt` 的分类注释。

## 验证与已知限制

- 本地（Windows）无法执行 Kotlin/Native 与 Xcode；iOS 三目标编译、模拟器构建、测试与 smoke 全部由 macOS CI 执行。
- iOS 真机原生运行时、minified 真机流程、TalkBack/Scanner/API 31+ 权限实机矩阵、GA4 DebugView 手工核对仍未覆盖（沿用 v3.3.4 的披露）。
- 本版本尚未跑 Firebase Test Lab 矩阵；v3.3.4 的 Test Lab 证据不适用于本版本。
- iOS smoke 的 PID 探测此前出现过一次「App 在跑但探测不到」；本版本已加 `ps` basename 一路与 `simctl terminate` 兜底，但那一轮的失配原因至今未定性（当时提出的「comm 是全路径」假设已被本轮 `method=pgrep-x` 推翻）。

## 待授权事项

tag `v3.3.5`、GitHub Release、Firebase Test Lab 证据 manifest、站点 changelog 卡片与 gh-pages 部署。
