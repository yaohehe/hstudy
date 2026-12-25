# HStudy v3.3.6 发布记录

> 状态：**已发布（2026-12-25）**。tag `v3.3.6`（annotated）打在清单合并提交 `ed6012e` 上，GitHub Release 由
> `release.yml` 创建；版本号 3.3.6 / versionCode 30306 在四处版本位点一致。发布细节与独立复核见下一节。

## 发布信息（2026-12-25）

- **tag / commit**：候选代码 C = `57b84ea`（main 头，含 #16–#39）；清单 commit `bbd72ef` 经 PR #40 合并为
  D = `ed6012e`（C..D 仅 `docs/release/test-lab-evidence-v336.json`，满足祖先 docs-only 规则）；annotated tag
  `v3.3.6` 打在 D 上。
- **流水线**：run `51802387867`。attempt 1 中 verify ✓、android-release ✓、**ios-release 因 macOS 容量被
  `cancelled`**（`runner_name` 为空、`steps=[]`，未上机，非代码失败）、publish skipped；owner 重跑失败作业后
  attempt 2 **四个 job 全绿**，publish 于 2026-12-25T15:37:04Z 创建 Release。
- **Test Lab 证据**（清单 `docs/release/test-lab-evidence-v336.json`）：单条矩阵
  `matrices/8068375892536350176` 覆盖两腿——Pixel 5/API 30（`bs.f7b9fc38860e8ef1`，234 通过 / 0 失败 / 3 跳过）
  与 Pixel 8/API 34（`bs.a1fef2846a844000`，235 通过 / 0 失败 / 2 跳过），均 en_US / 竖屏，执行页确认
  「使用 Orchestrator 运行」。跳过项全部按设计：R8 冒烟（debug 包）、两条宿主驱动权限腿（Test Lab 无 adb 前置）、
  一条 benchmark。清单里的 `apkSha256` 是本地未签名参考包（worktree 里 AGP 读不到 git，VCI 为
  `NO_VALID_GIT_FOUND`）；CI 构建非逐字节复现，哈希差异按设计只出 NOTE，出处由签名块内 VCI revision 自证。
- **Release 资产**（发布时 `gh release view` 读回）：
  - `HStudy-v3.3.6-signed.apk` 11,699,515 B，sha256 `a2ab52a570755288306265c85c2c25e3f3872ead612e1130964c5b4cbaeffd00`
  - `mapping.txt` 69,280,123 B，sha256 `49d3c686f9aac25989757e61c48848a7290b95fe8a3942e192dc68bcf4ca1a50`（非空）
  - `mapping.sha256` 78 B，sha256 `39ad23bb62dd44fdb8b9998923fb8c98bf890d3a5724ba3c2dd511374296a432`
  - `HStudy-v3.3.6-ios-simulator-unsigned.zip` 53,218,015 B，sha256 `578c75cba5e7b59aeda268ab47a88f31ada3a633f8067db60aef3988bc275e24`
- **下载后独立复核**：signed APK 字节 sha256 与 Release 登记一致；`META-INF/version-control-info.textproto`
  的 revision = `ed6012ed0d3027874465b381b5a94ab704f6dde7`（= tag commit）；apksigner（min 28+）显示证书
  `703e29910fd1f41769f1bc349344e5d98da1c41e693b4c4a54a58c0ca5fe2f00`，与 v3.3.5 同一发布密钥 lineage。
- **未随本版关闭**：P1-09、P1-10 仍 OPEN（见文末）；iOS 真机运行时、GA4 控制台 DebugView 目视、
  TalkBack/Scanner 实机等沿用未覆盖项不变。

## 本版已落地的变更

- `80d3c57` 版本号 stamp：3.3.6 / 30306（四处版本位点，`check_release_version.py --tag v3.3.6` 通过）。
- `73f9e31` `composeApp/proguard-rules.pro` 增加 `-dontobfuscate`（保留 shrinking 与 optimisation）。收益是崩溃栈与 mapping 无需反混淆即可读；代价是发布包 APK 增大 1.14%（实测 11,637,544 B vs 基线 11,506,199 B）且约 1164 个应用类名对外可读。**已逐类审计确认应用内没有任何按名字反射/JNI/`@Keep`/类名分支的依赖**，故关掉重命名不改变行为。注意：它**不能**让 minified 包跑插桩测试（见下条披露的背景，v3.3.5 已用五组实验证明不可行）。
- 权限矩阵自动化：`PermissionMatrixTest`（4 条用例）+ `scripts/permission_matrix.py`（宿主驱动）。
- PR #20（`306bf0b` + `a42bc1d`，合并为 main `3700332`）纯测试改动：root 返回不再断言平台
  自己决定的 finish/退后台，门轮询能熬过 Compose 层级暂缺的一瞬。只动 `AndroidBackAndDeepLinkTest`。
- PR #22（`41cda6c`）：`awaitStage` 带逐秒历史（同文件，+21/−2）。
- **`9c7ff6d` 隐私默认值改为「关」**（`UserPreferences.analyticsEnabled` 的缺省由 `true` 改成 `false`，
  `ParentSettingsScreen` 的 `initial` 同步）。原因不是新增策略，而是**修正与既有对外陈述的矛盾**：
  应用内文案（`SettingsStrings.kt:366`「开启"分享使用数据"后，才会向 Firebase 上报…」）、
  `docs/acceptance-v334-stability-remediation.md:49,106`「Android manifest 与 iOS 启动默认关闭采集」、
  站点 v3.3.4 卡片「隐私开关，默认关闭」三处都写的是默认关闭，而代码缺省 `true` 会让
  `AppGraph.bootstrap()` 在第一条 emission 上调用 `setAnalyticsCollectionEnabled(true)`——
  manifest 里 `firebase_analytics_collection_enabled=false` 只在那条协程跑完前有效。
  **设计文档 `docs/superpowers/specs/2026-11-07-hstudy-analytics-firebase-design.md:11` 当时写的是「默认开启」，本版以隐私口径为准，
  该 spec 的这一条被此变更取代。**
  **升级影响必须一并说明**：从未手动碰过这个开关的老用户，升级后 `analytics_enabled` 键仍不存在 →
  读作缺省 `false` → **停止上报**（崩溃/性能/使用统计都不再进 Firebase），需要家长主动打开才恢复。
  这条是有意选择（与告知一致），不是回归；GA4 DebugView 的手工核对也应在**缺省态**下先确认「无事件」，
  再打开开关确认「有事件」。

### 后续合并（#23–#38，main `ed305f9`，2026-12-19 至 2026-12-23）

- PR #23（`2cbca2e`）：匿名统计缺省关闭（`9c7ff6d`，见上）与 iOS 棘轮白名单改名（`3306605`：测试方法
  重命名后同步 `scripts/ios_known_failures.txt`；本地棘轮 `489 executed / 42 failed / 42 allowlisted` 通过）。
- PR #33（`47948aa`）：今日打卡的任务描述按界面语言本地化。
- PR #34（`ae56984`）、#37（`da2f498`）：家长审批卡的审批描述按界面语言显示，覆盖全部 8 种写入形态
  （完成任务： / 错题复习： / 举一反三思考: / 完成每日目标： / 每日学习目标全部达成奖励 / 习惯打卡: /
  完成布置任务: / 专注「目标」N分钟）；解析提取为纯函数 `approvalDescriptionText` 并由 `ParentPointsCopyTest`
  钉住两语，新模板登记进 `scripts/i18n_template_diff.py` 的 `DISCLOSED_RESIDUALS`。
- PR #24、#26–#32、#35、#36、#38：P1-10 无障碍整改、复测与文档归档（逐条归属、修复与复跑数据见
  [`docs/defect-p1-10-device-accessibility-warnings.md`](defect-p1-10-device-accessibility-warnings.md)）。

## 披露项：权限矩阵的证据边界（本版新增，务必照实读）

### 1. v3.3.5 已发布证据只覆盖「双拒绝」态，不覆盖已授予态

实测（API 35 模拟器，2026-12-10）：`pm clear` 后跑完整个插桩套件，设备侧仍是
`POST_NOTIFICATIONS: granted=false` 且 `SCHEDULE_EXACT_ALARM: deny`——
**AndroidJUnitRunner 1.6.2 不会自动授予任何权限**。测试 APK 的全部 14 个 dex 里也找不到
`grant-all-permissions` / `prompt-all-permissions` 这类 runner 开关字符串。

因此 v3.3.5 的两轮 Test Lab debug 矩阵（Pixel 5/API 30 与 Pixel 8/API 34，各 230 项、0 失败）
是在**通知权限与精确闹钟双双拒绝**的状态下执行的。它们证明的是降级链路不崩、行为正确，
**不能**被读成「已授予态也已验证」。`docs/release-v335.md:47` 当时已把「API 31+ 权限实机矩阵」
列为未覆盖，所以不存在需要撤回的对外声明；本条是把该未覆盖项的**具体形态**写清楚。

### 2. 已授予态无法在插桩用例内部构造，这是平台约束而非实现偷懒

任何把「已授予能力」改成「拒绝」的动作，系统都会立刻杀掉持有它的进程，AMS 死因明确：

```
pm revoke <pkg> android.permission.POST_NOTIFICATIONS
  ActivityManager: Killing <pid>:com.hstudy.app (adj 0): permissions revoked
appops set <pkg> SCHEDULE_EXACT_ALARM deny
  ActivityManager: Killing <pid>:com.hstudy.app (adj 0): schedule_exact_alarm revoked
```

而插桩进程**就是**被测应用进程，所以在用例里翻自己的权限只会得到
`INSTRUMENTATION_RESULT: shortMsg=Process crashed.`（crash 缓冲为空、无 `FATAL EXCEPTION`，
属外部 kill）。方向相反的动作（grant / appops allow）不杀进程，但只测授予态等于没测降级态。

结论与落地方式：`PermissionMatrixTest` 对设备状态**完全只读**；矩阵由
`scripts/permission_matrix.py` 驱动——每腿先 `am force-stop`，在应用未运行时设好
`pm grant|revoke` 与 `appops set allow|deny`，再各起一次 `am instrument` 并用
`-e notificationState` / `-e exactAlarmState` 把期望态传给用例核对。驱动会用
`dumpsys package` 与 `appops get` 读回设备真实状态，**状态没真的改成就 SKIP，不允许伪报**。

### 3. Test Lab 只能覆盖默认腿

Firebase Test Lab 在「安装」与「运行」之间没有 adb 步骤，所以远程矩阵只能执行不传参的默认腿
（= 双拒绝态）。已授予态、以及 granted×deny / denied×allow 两个混合态，**必须由本地或 CI 上连着
adb 的设备跑 `scripts/permission_matrix.py` 补证**。这是本版有意保留的边界，不是遗漏。

### 4. 本版已取得的权限矩阵证据（本地 API 35 模拟器）

- 五条腿全部 `OK (4 tests)`：granted×allow、granted×deny、denied×allow、denied×deny、设备默认，
  每腿都带设备侧读回（`device notif=… exact=…`）与请求态一致。
- 反向探针证明断言有牙齿：设备实际 granted 时声明 `denied` → `AssertionError: driver requested denied`、
  `Tests run: 4, Failures: 1`；设备实际 allow 时声明 `deny` → `AssertionError: driver requested deny`、
  `Failures: 1`。
- 与既有套件共存：全量插桩 `OK (234 tests)`（原 230 + 新 4），运行期间除收尾的
  `stop com.hstudy.app due to finished inst` 外没有外因 kill。

## Test Lab 可达的矩阵腿（v3.3.6，经两次修正后的最终口径）

### 方向性实测

- **授予方向安全**（API 35 探针，2026-12-11）：起点 `granted=false` / `deny`，进程内执行
  `pm grant` + `appops set … allow` 得到 `OK (2 tests)`、无 kill、读回 `granted=true` / `allow`。
- **拒绝方向杀进程**（见上一节）：`pm revoke` → `permissions revoked`；`appops set … deny` →
  `schedule_exact_alarm revoked`。

### 第一次修正：Test Lab 的安装态不是「双拒绝」

`matrix-30ggs81smv414`（5 台虚拟设备，API 31/33/34/35/36，2026-12-13）失败：

```
java.lang.AssertionError: default POST_NOTIFICATIONS should be denied on a fresh install
  at PermissionMatrixEscalationTest.a1_deviceDefaultState(PermissionMatrixEscalationTest.kt:74)
```

在 API 33/34/35/36 全部失败，API 31「通过」——但那是因为 33 以下没有 `POST_NOTIFICATIONS`
这个运行时权限、断言被跳过，**属于假通过**。结论：**Test Lab 的安装态已授予 `POST_NOTIFICATIONS`**，
我此前把本地 AVD `pm clear` 后读到的 `granted=false` 当成了普适默认态。

（`SCHEDULE_EXACT_ALARM` 在 Test Lab 上是否也预授予**仍未测到**：a1 在第 74 行就中断，
精确闹钟那条断言从未执行。不猜。）

### 由此确定的设计原则

**断言只写用例自己能确立的东西。** 于是本类只覆盖「往上抬」可达的部分：

| 用例 | 断言内容 | 为什么成立 |
|---|---|---|
| `a1_controllerAgreesWithPlatformAtStart` | 控制器读到的 == 平台读到的 | 与设备默认态无关，任何环境都成立 |
| `a2_allowExactAlarmIsVisibleAndChangesNothingElse` | 自己 `appops allow` 后精确闹钟为真；通知态未被这次操作改变 | 两项都是本用例自己造成的 |
| `a3_grantAndAllowAreBothVisible` | 自己 `pm grant` + `appops allow` 后两项皆为真 | 同上 |

**任何以「拒绝态」为前提的腿都不在本类**，而在宿主驱动的只读矩阵 [PermissionMatrixTest]：
那里状态由 adb 在进程启动前设好，且每条腿都有 `dumpsys` / `appops` 读回，设不成功就 SKIP——
被 denied 的 `granted×deny`、`denied×deny` 等组合只能在那里覆盖。

同时**移除了整套 `mode` 参数机制**：腿之间不再互斥、无需选择，而 Test Lab 控制台本来也传不了
插桩参数（实测 2026-12-12：向导第 1/2 步、「其他选项」、设备选择弹窗均无该字段）。本类现在
**不需要任何参数**，全量套件里自然执行。

### 验证记录

- 2026-12-11（API 35 本地）：chain / notifOnly 两模式各自的状态读回与执行数均符合预期。
- 2026-12-12（API 35 本地）：默认 chain 的全量套件 `OK (238 tests)`（334 秒），终点
  `granted=true` / `allow`，除收尾 `stop … due to finished inst` 外无外因 kill——即升级权限
  不会破坏其它用例。这一点在重构后依然成立。
- 2026-12-13（Test Lab 5 台）：暴露了本节的错误断言；同时确认新测试包已生效（升级腿被执行而非跳过）。

**取证方法提醒**：`am instrument` 对被 assumption 跳过的用例同样打印 `OK (N tests)`，
所以「全过」与「全跳过」在这一行上无法区分。相关结论一律以**设备状态读回**为准
（`dumpsys package` 的 `granted=` 与 `appops get` 的模式），不看 `OK` 行。

## Test Lab 远程执行的工程约束（v3.3.6 实测，避免下次重复踩）

### 1. 控制台没有插桩参数字段，也无法用构建绕过

实测 2026-12-12：向导第 1 步、第 2 步、展开的「其他选项」、设备选择弹窗，**均无「其他插桩参数」输入框**。
可配置项只有：测试超时、Android Test Orchestrator、分片、矩阵标签、另存为预设。

因此曾设想的绕过办法——把 `class` 过滤烧进测试包——**已被实验否定**。在 `composeApp/build.gradle.kts`
的 `defaultConfig` 里加 `testInstrumentationRunnerArguments["class"] = "…"` 之后：

| 检查 | 结果 |
|---|---|
| 构建出的测试 APK 中 `<instrumentation>` 节点 | **没有**任何 `<meta-data>` 子节点 |
| 该 APK 是否因这次改动重新生成 | **没有**（mtime 未变，任务判定 UP-TO-DATE） |
| 不带 `-e class` 实跑 | 仍执行 **237 条**，不是预期的 9 条 |

结论：**在本项目的 KMP/AGP 配置下，`testInstrumentationRunnerArguments` 不会到达 runner**，
远程无法按类过滤，也无法按参数选择测试行为。这直接决定了权限升级腿的设计约束——
`PermissionMatrixEscalationTest` 必须**不依赖任何参数就能跑**，且**只断言自己能确立的东西**。

### 2. iOS 腿可能因 macOS 容量被「取消」，不要当成代码失败

PR #18 的合并后 head `1db23e8` 上，iOS job 的 GitHub 检查显示为 fail，但 job 实际结论是 **`cancelled`**，注解原文：

```
failure: The job was not acquired by Runner of type hosted even after multiple attempts
notice : Due to capacity constraints, jobs targeting macOS arm64 runners may experience longer queue times.
```

且 `runner_name` 为空、`steps` 为空数组——**该 job 从未上机**。注意**不要用 `started_at` 判断有没有上机**：
2026-12-16 对 PR #20 的 iOS job（`49591087222` / job `152975040493`）重跑，同样是
`conclusion=cancelled`、`runner_name=""`、`steps=[]`，但 `started_at=2026-12-15T22:39:11Z` **有值**
（那是排队开始时间）。可靠信号只有 `runner_name` + `steps` 为空。

判读方法（按此顺序，不要只看 `gh pr checks` 的 pass/fail）：

1. `gh run view <id> --json jobs` 看 job 的 `conclusion` 是否为 `cancelled`；
2. `gh api repos/<owner>/<repo>/check-runs/<check_run_id>/annotations` 取容量提示；
3. 看 `runner_name` 与 `steps` 是否为空——两者皆空即从未上机；`started_at` 有值也不代表跑过。

**被取消 ≠ 未验证**：`e7a42e7`（main，`1db23e8` 的祖先）自身 Android/iOS 双绿
（`49310912730` / `49310912783`），而 #18 相对它只多改了 `AndroidBackAndDeepLinkTest.kt`
——纯 `androidTest` 文件，不参与 iOS 编译。所以该缺口由祖先覆盖，#18 据此合并为 `9883b8d`。

同一时段 main 上 `e7a42e7` 的 iOS run 也长时间排队，说明这是**当时的普遍容量现象**，不是本 PR 的特例。

### 3. 配额与设备形态

Spark 计划：**物理设备 5 个作业/天、虚拟设备 10 个作业/天，且「每台设备算一个作业」**——
一条 5 台的矩阵就吃掉 5 个。真机列表里 API 31/33 常标「低」可用性，排队更久。
物理设备带厂商定制层（One UI / ColorOS 等），所以真机结果只能证明「该 API 级别 + 该厂商环境」，
不能直接归因为 AOSP 行为差异；反过来真机通过而虚拟失败，则更像虚拟镜像的时序特征。

### 4. 纯文档合并不会触发 push CI，main 头可能一个 check 都没有

`ci.yml` 的 `paths-ignore: ['**.md', …]` 只挂在 **push** 触发器上（`pull_request:` 没有过滤器），
所以文档 PR 自己会跑 CI，但**合并进 main 之后那个新 main 头不会跑任何东西**。实测：
`da30f56`（PR #19 的合并提交）`check-runs` 返回**空列表**，而 `9883b8d`、`e7a42e7` 各有 2 条 `build` 且全部 success。

用「祖先已双绿」来填补某个 job 的容量缺口时，**必须往回找最近一个真的跑过 CI 的 main 头**，
不能把当前的 main 头当作已验证基线。PR #20 的 iOS 依据因此是 `9883b8d`（Android+iOS 双绿）
而不是 `da30f56`（无任何 check）。

## 披露项：两条导航断言的错误，以及它们为什么一度被当成产品缺陷（`306bf0b`，PR #20）

v3.3.4 整改的 Test Lab 复测里，`AndroidBackAndDeepLinkTest` 在虚拟 API 31/33 上稳定红。
逐条查下来，**两个都是测试自己的问题，产品行为没有缺陷**——但两者都只有实测才能看见。

### 1. root 返回断言编码的是 Android 12 之前的语义

[Tasks and the back stack](https://developer.android.com/guide/components/activities/tasks-and-back-stack)
写明：在任务根按返回，**Android 11 及以下系统 finish 该 activity；Android 12 及以上是把 activity 连同任务
移到后台，而不是 finish**。原用例 `rootBackFinishesNormally` 无条件断言 `isFinishing`，所以在 API 31+
只可能超时。实测（诊断用例，未入库）：

```
matrix-5379360305149422520（虚拟 API 31、33）/ matrix-7262351717813313495（真机 Galaxy A13 5G, API 33）：
DIAG rootBack: finished=false taskRootBefore=true taskRootAfter=true isFinishingAfter=false stateAfter=CREATED
```

三种设备形态给出同一个结论：**任务退到后台、activity 停在 CREATED、没有被 finish**。

**并且这条断言原本存在假通过通道**：`runCatching { composeRule.activity }.getOrNull()` 会把「句柄读不到」
变成 `null`，而条件恰好接受 `null`。同一个原始用例在本地一台 API 35 模拟器上连跑三次得到三种结果
（pass、pass、`state=RESUMED isFinishing=false`），所以「虚拟 API 34/35/36 通过」**从来不是「back 会 finish」的证据**。
此前把这三档绿当作依据的说法，在此明确撤回。

替代用例 `rootBackNeitherCrashesNorStrandsTheUser` 的原则是**不去替平台做它已经做了的决定**：
直接持有 activity（不留 `null` 逃逸）、接受 finish 与退后台两种结局皆可、仅在应用仍在前台时
才断言根屏依旧可交互。退后台后框架自身的 idle 也可能把任务重新带回前台，因此两种方向都不作为断言。

### 2. 冷启动深链用例在「层级暂缺的一瞬」上抖动

上一节 `awaitStage` 诊断改动（PR #18）落地后的第一次运行就把它抓出来了：

```
[cold-recreation parent authorization] "🔒 请输入家长密码" should have disappeared —
probe threw after 7322ms of 30000ms; cause: java.util.NoSuchElementException: List is empty.
```

`hasNode()` 轮询 `fetchSemanticsNodes()`，而在交接过程中 Compose 层级不存在的那一瞬，它是**抛异常**而不是
返回空列表。轮询存在的意义就是熬过这样的瞬间，所以 `hasNode` 现在把这一类异常当作「不在屏上」继续轮询；
真正的异常仍然原样上报给 `awaitStage` 并按类名列出。

### 验证

- 本地 API 35 模拟器：`AndroidBackAndDeepLinkTest` **连续 6 次**全部 `OK (9 tests)`、`class_failures=0`
  （修复前是 3 次里红 1 次）；全量插桩 `OK (237 tests)`（475 秒）。
- Android CI：run `49591087654` 在 head `306bf0b` 上 ✓ 7m14s。iOS 腿两次 `cancelled`
  （容量，非代码；判读见上一节 2 与 4），其缺口由祖先 `9883b8d` 的 Android+iOS 双绿覆盖——
  本次改动只有一个 `androidTest` 文件，不参与 iOS 编译。
- Test Lab 远程确认**第一次尝试无效**（包对错），改用 debug 包对之后的结果见下面「### 3.」。
  第一次（虚拟 API 31 + 33，`matrix-2oihd5swzkmpn` /
  `matrices/6566675869808246709`）**不是用例失败，而是整轮 0 条结果**：
  `Test run failed to complete. No test results`，两台设备同样的
  `FATAL EXCEPTION: main / Process: com.hstudy.app`

  ```
  java.lang.NoClassDefFoundError: Failed resolution of: Landroidx/tracing/Trace;
      at androidx.test.runner.AndroidJUnitRunner.onCreate(AndroidJUnitRunner.java:307)
  Caused by: java.lang.ClassNotFoundException: androidx.tracing.Trace
  ```

  原因是**上传的包对错了**：这一轮用的是 CI 产出的 release 包对

  ```
  HStudy-v3.3.6-release.apk            sha256 589eeeb75968e7796d87143fddf6f6265401c96dea62a09609755b06807a06d6
  HStudy-v3.3.6-release-androidTest.apk sha256 4b6c649ebbbea6e35f116919be85ca9af42cdab5c1bcc9a91ee8bdbca541feb7
  ```

  而 `androidx.tracing` 在 release 形态下被裁剪掉、插桩一启动就崩，这件事 **v3.3.5 已经用五组实验证明结构性不可行**
  （见本文「本版已落地的变更」第 2 条与 `docs/release-v335.md:53-65`）。产物名里的 `testlab-release` 指的是
  供 Robo 使用的发布包，不是插桩矩阵该用的包——把它当作插桩上传目标是我这次的判断失误，
  与本次代码改动无关。正确的重跑必须用 debug 包对：

  ```
  HStudy-v3.3.6-debug.apk            sha256 b7d023ef4f62e3ad71c402a9f2613e287a7260cb49160c8b0bed8df75a1045a7
  HStudy-v3.3.6-debug-androidTest.apk sha256 2bf2acbedd06993c455fc4423609f249b5970021bd85b25d3bd07226bbc05de3
  ```

  两个 debug 测试包都已核对：14 个 dex 中含新用例名 `rootBackNeitherCrashesNorStrandsTheUser`，
  旧名 `rootBackFinishesNormally` 为 0，且取自 head 为 `306bf0b` 的 run `49591087654`。
  配额提醒：Spark 虚拟设备 10 作业/天、**每台设备算一个作业**，本日已消耗 5 + 2 = 7，剩 3，
  因此重跑最多再开 2 台（API 31 + 33）。

**方法论沉淀**：凡断言由系统决定的结果（生命周期、进程存亡、权限对话框），用例只能断言
「没有崩、没有把用户困住」；凡用 `runCatching { … }.getOrNull()` 包起来的句柄，`null` 必须算失败而不是通过。

### 3. 改用 debug 包对之后的远程结果，以及它证伪了第一版替代断言

`matrix-17jun0ktg3hpb` / `matrices/6841460420288820890`（虚拟 API 31 + 33，2026-12-16 07:51，
上传的是上面那对 **debug** 包，head `306bf0b`）：

| 设备 | 结果 |
|---|---|
| 虚拟 API 33 | **237/237 全绿**——`rootBackNeitherCrashesNorStrandsTheUser` 与 `coldActivityRecreationDeepLink…` 都过了 |
| 虚拟 API 31 | 1 红：`rootBackNeitherCrashesNorStrandsTheUser`，`IllegalStateException: No compose hierarchies found in the app`，落在 `assertExists`（`AndroidBackAndDeepLinkTest.kt:242`） |

也就是说**第一版替代断言自己也是错的**：它用 `activity.lifecycle.currentState <= STARTED` 当作
「是否已交给系统」的判据，而 Test Lab 虚拟 API 31 上，root 返回之后 **lifecycle 仍是 RESUMED、
Compose 层级却已经整块 detach**。于是判据选了「仍在前台」这一支，紧接着一句 `assertExists()`
就撞上没有层级的现场。所以 lifecycle 状态**两个方向都不能**当作「用户正看着应用」的代理。
`a42bc1d` 把判据换成「层级是否附着」（`composeHierarchyAttached()`：有层级但匹配不到 = 空列表；
没有层级 = 抛 `IllegalStateException`），只保留可证伪的那一半断言。
PR #20 在 `a42bc1d` 上 Android 与 iOS **双双转绿**，已合并为 main `3700332`。

### 4. 家长授权交接的 30 秒超时：已排除三种解释，根因未定（本版的已知缺口）

`parentDeepLinkWaitsForPasswordThenNavigatesAndConsumesRoute` 与
`coldActivityRecreationDeepLink…` 的这一步会偶发红：

```
[warm parent authorization] parent_weekly_report should have been rendered —
timed out after 30013ms of 30000ms; cause: ComposeTimeoutException
```

测得的红率：类整体连跑 **2/11**；单跑该用例 **1/10**；另写的一版逐秒时间线探针 **0/20**。
隔离执行下从按下正确口令到「门关＝路由消费＝周报渲染」恒定落在 **17.9–19.2 秒**
（PBKDF2 600k 次迭代，30 秒的绑只有约 2 倍余量）。

关键证据来自 `41cda6c` 加的逐秒历史：整个 30 秒窗口内状态**始终是**

```
pendingRoute=null, roleSelect=true, passwordGate=true, weeklyReport=false
```

而它前面的「门已消失」和「路由已消费」两步都是**通过**的。所以真实顺序是：门关过一次 →
路由被消费 → 应用退回角色选择页、门重新打开，然后**静止 30 秒**。据此已排除：

- **不是慢**——窗口内状态完全不变，加大超时无济于事，只会掩盖；
- **不是进程/用例间串扰**——单跑（同进程只有这一条）照样红；
- **不是 Activity 重建**——探针里活动身份 `act=` 全程一致。

**尚未根因，已按 P1-09 立案**：完整现场、三条已排除解释、候选机制与关闭门槛见
[`docs/defect-p1-09-parent-authorization-regression.md`](defect-p1-09-parent-authorization-regression.md)。
后续取证入口是 `41cda6c`（PR #22）的逐秒历史——下一次红会自动带上序列，不需要再专门写探针。

## 沿用 v3.3.5 的未覆盖项

iOS 真机原生运行时、TalkBack/Scanner 实机仍未覆盖；minified 包的插桩测试
在 v3.3.5 已被五组实验证明结构性不可行（AGP 把共享类从测试 dex 输入里剔除，R8 又会重命名/裁剪），
该面仍由 Robo 覆盖。权限矩阵的 API 31/33/34/35/36 腿现在可由 Test Lab 的两个矩阵覆盖（见上一节），
连着 adb 的设备跑 `scripts/permission_matrix.py` 仍是最直接的复核手段。

### GA4 DebugView 核对（2026-12-17，**只完成设备侧，控制台侧未完成**）

在 API 35 模拟器上对 `9c7ff6d` 的包做两态核对（`pm clear` 后全新安装态）：

| 状态 | 开关 | 设备侧证据 |
|---|---|---|
| 缺省（从未碰过） | `uiautomator` 读到 `checked=false` | `FA: App measurement disabled via the manifest`，**0 条事件日志** |
| 打开后 | `checked=true` | `FA: Logging screen view … parent_home / role_select / child_home`，并有 `Connecting to remote service` + `Processing queued up service tasks: N` |

两点结论成立：**新缺省确实是关**（UI 与 Firebase 行为一致，隐私文案从此为真）；**Firebase 链路本身没坏**
（打开即产事件），所以缺省态的沉默是 consent 门，不是配置失效。
另外这组对照顺带排除了一个疑虑：`setprop debug.firebase.analytics.app` 打开的 DebugView 模式
**不会绕过** consent 门（两次都在 debug 模式下，事件只在打开后出现）。

**未完成的部分要说清**：Firebase 控制台的 DebugView 面板在三次重载（含应用保持前台、事件持续产出）
后仍停在「正在加载…」，因此**没有拿到"事件在 GA 控制台可见"的目视证据**；设备侧只到
"SDK 已交给 Play services 队列"这一层。核对完成后已 `setprop debug.firebase.analytics.app .none.`
并 `pm clear com.hstudy.app` 复原。剩余项：控制台 DebugView 目视确认事件名与**无敏感标签**。

本版另有两项**已立案未关闭的产品缺陷**：

- **P1-09**：家长授权成功后退回角色选择页、深链路由被丢弃（累计 **3/76 ≈ 4%**，Test Lab 未复现），
  见 [`docs/defect-p1-09-parent-authorization-regression.md`](defect-p1-09-parent-authorization-regression.md)。
  在它关闭之前，本版不应把这条链路描述为"已验证"。
- **P1-10**：物理机 Galaxy A13 5G 的 Robo 无障碍审计基线为 **9 条警告**（触摸目标 5、内容标签 4）。
  经 #24–#35 多轮整改与 12-23 同机型复跑（`matrix-1jtpom2mxmu8k`，被测包 `be6a88c`），现为
  **2 条警告 / 27 条建议**：内容标签警告清零；剩余 2 条均为触摸目标「7dp」测量
  （Reward store management “+” FAB 宽度 7dp、Assign today's task 删除按钮高度 7dp），
  本地 API 35 模拟器布局复现不了（可点节点均 ≥48dp），尚未定性，该项保持 **OPEN**，
  见 [`docs/defect-p1-10-device-accessibility-warnings.md`](defect-p1-10-device-accessibility-warnings.md)。
  在关闭之前，站点「48dp 触控」的对外表述应视为**未完全成立**（v3.3.6 卡片按此措辞披露）。

## 发布前待办（已全部完成，2026-12-25）

- [x] 提交 `docs/release/test-lab-evidence-v336.json` 证据清单（PR #40，清单 commit = `57b84ea`）。
- [x] 仓库变量 `TEST_LAB_EVIDENCE_URL` / `TEST_LAB_API34_EVIDENCE_URL` 指向本次矩阵（publish 实跑通过即为证）。
- [x] 站点 v3.3.6 卡片与 `ins_ver`（PR #39 草稿 + 发布后日期回填 `2026-12-25`）。
- [x] 打 annotated tag `v3.3.6` → `release.yml` verify / android-release / ios-release / publish 全绿，
  GitHub Release 已创建。
- [x] 本文件状态改为「已发布」，实际 tag、资产 sha256 与日期已写入「发布信息」一节。
