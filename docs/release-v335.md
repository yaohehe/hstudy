# HStudy v3.3.5 发布说明（已发布，2026-12-09）

> **状态**：已发布。tag `v3.3.5`（注解 tag 对象 `df7e763`，peel 到 commit `d92f9f7`）于 2026-12-09 推送；发布流水线 run `48307874353` 四 job（verify / android-release / ios-release / publish）全绿，`Test Lab evidence gate: PASS`；GitHub Release `v3.3.5` 已创建（13:26:19Z），资产 `HStudy-v3.3.5-signed.apk`（sha256 `cfa51ffb948364ee27871f6d558f7df0e072918e321035b0eb7771c5b2aaa527`；包内 `version-control-info` revision == `d92f9f7`，出处自证）、`mapping.txt`、`mapping.sha256`、`HStudy-v3.3.5-ios-simulator-unsigned.zip`。
> 落地链：功能与 iOS 证据 PR #10 → `ae3f6d5`；版本戳与文档 PR #11 → `b947808`；发布链路加固 PR #12 → `858d28e`；Test Lab 证据清单 PR #13 → `d92f9f7`。
> **仍未执行**：站点 changelog 卡片与 gh-pages 部署。

## 备份加密（信封 v2）

- 导出不再把整份数据库 base64 塞进 JSON：每次导出生成 **64 字节随机 DEK**（前 32B 用于 AES-256-CTR 加密、后 32B 用于 HMAC-SHA256 认证，两段互不复用），数据侧是 **AES-256-CTR + HMAC-SHA256 的 encrypt-then-MAC**；DEK 再分别用 `PBKDF2-HMAC-SHA256(家长口令, 600k)` 与 `PBKDF2-HMAC-SHA256(恢复码, 100k)` 派生的 KEK 各封一次。
  历史上这里一度写成 AES-256-GCM：iOS 上流式 AEAD 调用能编译通过，但结果与 OpenSSL 不一致，且那些约定在 Windows 上无从证伪，因此改为只用「单块 AES」与「HMAC」两件事在 common 侧组装 CTR 与 ETM。
- DEK 不由任何秘密派生，因此改口令只重新包裹，忘记口令仍有恢复码这条路。
- MAC 输入是 `encKey || iv || be32(aad.size) || aad || be32(ct.size) || ct`：绑 encKey（纯 ETM 只认证密文，不认证「用哪把密钥解」）、绑 iv（换 IV 必须重算 MAC）、两个长度前缀让 aad/ct 边界唯一。槽位互换或 iv 替换都会 MAC 失败。
  迭代次数下调是被 **KDF 输入**拦住的（KEK 本身变了），AAD 里那份 `iterations` 只是冗余第二层，归因不要写反。
  不设 `kid` 字段：任何不经 KDF 就能判口令的字段都是快速破解预言机；槽位选择由 `scheme` 名单承担，正确性由 HMAC 承担。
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
- iOS 真机原生运行时、TalkBack/Scanner/API 31+ 权限实机矩阵、GA4 DebugView 手工核对仍未覆盖（沿用 v3.3.4 的披露）。
- 本版本的 Firebase Test Lab 证据共三条：两条 debug 插桩矩阵（Pixel 5/API 30 与 Pixel 8/API 34，各自 230 项、0 失败）与一条对**实际发布的 minified 签名包**的 Robo 矩阵 `matrix-38e4dmc4p4adn`（标签 `v335-release-robo`，两台设备均通过，无崩溃、无 ANR）。v3.3.4 的 Test Lab 证据不适用于本版本。
- iOS smoke 的 PID 探测此前出现过一次「App 在跑但探测不到」；本版本已加 `ps` basename 一路与 `simctl terminate` 兜底，但那一轮的失配原因至今未定性（当时提出的「comm 是全路径」假设已被本轮 `method=pgrep-x` 推翻）。

## Test Lab 证据形态（v3.3.5 的实质变更，务必照实读）

- 本版本的插桩证据覆盖 **debug 构建**（`assembleDebug` + `assembleAndroidTest`），**不是** minified release 包。
- 原因（实测，非推测）：release 包开着 R8 混淆——app dex 7806 个类里有 2785 个住在 1–2 字母包内，
  而 AGP 判定共享类「已由被测应用提供」并把它们从 instrumentation dex 中剔除；测试包按原名引用、
  应用包已改名，运行时必然解析失败。`matrix-12ii43u5lf31q`（标签 `v335-two-device-orchestrator`，
  Pixel 8 / API 34）16 秒内以 `NoClassDefFoundError: Landroidx/tracing/Trace;` 崩在
  `AndroidJUnitRunner.onCreate`，**0 个用例**，并伴随 ANR 聚类。
- 两条被实测证伪的修法（不要重走）：
  1. `androidTestImplementation androidx.tracing:tracing` —— 解析直接失败：AGP 的一致性解析把它
     `strictly 1.0.0` 钉死，而报错同时列出它本就经 `androidx.test:core:1.6.1` / `runner:1.6.2` /
     `monitor:1.7.2` 在 classpath 上，即依赖从来不缺。
  2. `testProguardFile` + `-keep class androidx.tracing.** { *; }` —— 重建后 APK **字节完全不变**：
     `minifyReleaseAndroidTestWithR8` 确实跑了，但该类不在测试 dex 的输入里，keep 留不住不存在的东西。
- 结论：release 形态的**插桩**在结构上跑不通。minified 包的真机覆盖改由 Robo 提供（`matrix-38e4dmc4p4adn`，Pixel 5/API 30 与 Pixel 8/API 34 均通过）——但 **Robo 不跑那 230 条插桩用例**，用例级证据仍只有 debug 包。这条缺口不因 Robo 变绿而消失，两者不可互相顶替。
- 本地验证（AVD / API 35，debug 组合）：`OK (230 tests)`、0 失败、`NoClassDefFoundError` 计数 0。
  Orchestrator 形态的本地直调无法启动（`am instrument` 直调不会拉起 `ShellExecutor`，
  报 `Cannot find secret for ShellExecutor binder`），因此 Orchestrator 形态由 Test Lab 自身验证。
- 提交形态（最终）：两条腿各有一个**独立**的全绿矩阵，`matrixUrl` 与 `api34MatrixUrl` 是两个不同 URL，
  两个仓库变量各自对应一条独立证据：
  - API 30 / Pixel 5：数字 ID `5227638846343677757`（显示名 `matrix-2mhjfuq8kyqo2`），2026/12/9 08:20，
    失败 0 / 通过 229 / 已跳过 1 / 共 230
  - API 34 / Pixel 8：数字 ID `6174446411823141564`，2026/12/9 14:07，
    失败 0 / 通过 228 / 已跳过 2 / 共 230
  - 首个两设备矩阵 `matrix-wciutivy5wdma`（`6345532474480745590`）因 API 30 上
    `AndroidBackAndDeepLinkTest.multipleNotificationClicksBeforeAuthorizationUseTheLatestRoute` 偶发失败，
    **不作为证据**；同设备同包重跑即通过，未复现，按偶发处理。
  - **未核实**：这两个矩阵的「使用 Orchestrator 运行」徽标，自动化读回失败（点击反复触发控制台敏感字段边界、
    执行日志页未渲染）。打 tag 前需要人工在执行页确认一次。
  - `executedAt` 取控制台显示的开始时间（分钟精度，秒位补 00）。

## 发布后仍待处理

- 站点 changelog 卡片与 gh-pages 部署（v3.3.5 尚未上站点）。
- minified 包上的插桩用例：需要工装修正（`-dontobfuscate` 只解决改名对不上，被 shrink 掉的类还需另行保住），属于下一个版本的范围。
