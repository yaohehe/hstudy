# HStudy v3.3.4 稳定性整改设计

**日期**：2026-11-29  
**基线提交**：`305d49c969cc811dc7be35167647fcd0f544df70`（tag `v3.3.3`）  
**目标分支**：`remediation/v334-stability`  
**目标工作树**：`D:/game/hstudy-1/.worktrees/remediation-v334-stability`  
**目标版本**：`3.3.4` / `versionCode 30304`  
**状态**：用户已确认设计；本文件与后续实施计划保持未提交，等待复核

## 1. 目的

依据两份 v3.3.3 审查报告，对已确认的 P0/P1 缺陷、无障碍问题、备份迁移闭环和 Firebase 可观测性缺口进行分批整改，形成可复测、可审计、可发布的 v3.3.4 候选版本。

输入报告：

- `docs/reviews/antigravity-v333-product-review-2026-11-29.md`
- `docs/reviews/antigravity-v333-robo-m3-firebase-review-2026-11-29.md`

原始报告仍保留在根目录 `D:/game/hstudy-1/docs/`，本工作树内的副本仅作为整改规格输入。

## 2. 已确认决策

1. 采用分阶段整改：v3.3.4 先完成 P0/P1 稳定性、无障碍、备份、生命周期、Crashlytics/R8 与关键自动化；NavigationBar、NavigationRail、孩子首页主线化、任务表单整合留到 v3.4.0。
2. 从 `305d49c` 新建独立工作树，不使用根目录旧 `main`，也不修改已发布的 feature 工作树。
3. 执行方式为风险优先、单工作树、不提交。每批先写失败测试，再修代码，最后运行对应闸门。
4. Crashlytics 与 Performance Monitoring 复用现有“分享使用数据”隐私开关；关闭时不初始化 SDK。
5. 本轮授权在验证与复测完成后暂停。commit、push、PR、合并、tag、GitHub Release 和网站部署均需后续逐项确认。
6. iOS 真机、签名归档和 macOS 运行证据在当前 Windows 环境记为 `ENVIRONMENT_BLOCKED`，不得伪装为通过。

## 3. 范围

### 3.1 v3.3.4 包含

- 导航栈与相机/文件选择结果的进程死亡恢复。
- 精确闹钟权限合规、通知权限状态与系统设置引导。
- 周报周一起点在所有 locale 下的确定性修复。
- 设置页整库备份导出/导入与 iOS 恢复后防误操作。
- 迁移前 WAL/SHM 一致性备份。
- Firebase 无障碍 Error、低对比度、内容标签、图表语义、字阶和减弱动效修复。
- 列表稳定 key、生命周期感知 Flow 收集、首页跨午夜刷新。
- 番茄钟到期系统提醒及取消/完成同步清理。
- Crashlytics、Performance Monitoring、隐私开关与 R8/mapping。
- P0 业务 instrumentation、Robo 脚本资产化和复测矩阵。
- 版本号、发布说明、Test Lab 证据清单与发布闸门加强。

### 3.2 v3.3.4 不包含

- NavigationBar/NavigationRail 与 43 路由信息架构重构。
- 孩子首页“今日主线 + 单一主 CTA”改版。
- 任务布置/管理/模板入口整合与长表单整体重构。
- 新手引导、Emoji 矢量化、FCM、In-App Messaging、Remote Config、App Distribution 的完整产品化。
- Test Lab 到 Developer Device Platform 的实际迁移；仅保留脚本与迁移评估。
- iOS TestFlight/App Store 签名发布；仅准备 macOS CI 和真机检查清单。

## 4. 证据口径

每个发现必须使用以下最终状态之一：

- `CONFIRMED`：确定性测试或真实运行复现了危害行为。
- `NOT_REPRODUCED`：有效 targeted test 运行后未复现。
- `ENVIRONMENT_BLOCKED`：缺少设备、系统、签名或 macOS 环境，不能判定已修复。
- `NOT_A_DEFECT`：行为符合既定契约，或报告前提不成立。

规则：

- 编译失败、Fake DAO、静态推断、Robo 点击成功都不能替代真实业务证据。
- 数据库与备份结论必须使用真实 Room/SQLite/文件操作。
- 平台权限、进程死亡、通知与相机结论必须来自 Android instrumentation 或真机。
- 每个修复必须先有针对该缺陷的 RED，再由同一测试或等价 runtime 验证 GREEN。
- 复测矩阵与旧基线分开保存，不覆盖失败证据。

## 5. 整改项与批次

| ID | 优先级 | 整改项 | 批次 |
|---|---|---|---|
| R-01 | P0 | 导航栈、相机、文件选择器进程死亡恢复 | B1 |
| R-02 | P0 | 移除 `USE_EXACT_ALARM`，补权限状态与降级 | B1 |
| R-03 | P1 | 周报 `weekStart` 修复 | B1 |
| R-04 | P1 | 番茄钟到期系统提醒与取消 | B1 |
| R-05 | P0 | 密码门、审批入账、拍照、备份 P0 自动化 | B1/B5 |
| R-06 | P1 | 设置页备份导出/导入与 iOS 恢复遮罩 | B2 |
| R-07 | P1 | 迁移前 WAL/SHM 一致性备份 | B2 |
| R-08 | P1 | 无障碍 Error、对比度、标签、触控与语义 | B3 |
| R-09 | P1 | 字阶、减弱动效、列表 key、生命周期与跨午夜 | B3 |
| R-10 | P1 | Crashlytics/Performance 隐私门控与净化 | B4 |
| R-11 | P1 | R8、keep 规则、mapping 与 Release 回归 | B4 |
| R-12 | P1 | 复测矩阵、证据清单、发布闸门与秘密扫描 | B5 |
| R-13 | P2 | 设置页过时翻译提示、版本号与隐私摘要 | B3 |

## 6. 架构设计

### 6.1 导航状态恢复

- 为 `AppNavigator` 实现 `Saver`，保存 `startRoute` 与有序 `backStack`。
- `rememberAppNavigator` 改为 `rememberSaveable(saver = AppNavigatorSaver)`。
- 恢复时校验路由非空、栈顶合法；非法状态回退到 `RoleSelect`。
- 保留现有 `navigate`、`navigateSingleTop`、`popBackStack`、`navigateAndClearStack` 语义。
- 不引入 AndroidX Navigation，避免扩大平台依赖。

### 6.2 相机与文件选择结果

- 新增 Android 持久化请求存储，使用 UUID 请求 ID 和应用私有 JSON 记录请求类型、创建时间、暂存路径。
- `CameraCaptureActivity` 从 Intent 读取请求 ID，不再依赖静态 callback；照片写入请求对应暂存文件，结果以原子方式写入结果文件。
- `FilePickerActivity` 读取请求 ID，将选中内容复制到应用私有暂存文件，避免 URI 授权在进程死亡后失效。
- UI 使用 `rememberSaveable` 保存请求 ID，并通过 `StateFlow` 观察结果；消费后删除请求与暂存文件。
- 启动时清理超过 24 小时的未完成请求；取消、权限拒绝、异常均写入明确的失败结果。
- 进程死亡后重新进入页面，可根据请求 ID 恢复结果或展示可重试状态。

### 6.3 权限与提醒

- Manifest 删除 `USE_EXACT_ALARM`，保留 `SCHEDULE_EXACT_ALARM`。
- 新增平台权限状态接口，Android 返回通知权限与精确闹钟权限状态。
- 设置页和日程页展示状态条；点击跳转系统应用设置。
- 精确闹钟不可用时使用 `setAndAllowWhileIdle` 或非精确调度，并在 UI 明示可能延迟。
- 番茄钟启动时注册一次性到期提醒，完成、停止、跳过或会话替换时同步取消。

### 6.4 周报

- 抽取 Android/JVM 纯函数 `weeklyReportWeekStart(calendar)`；因依赖 `java.util.Calendar`，实现放 `androidMain`，测试放 `androidUnitTest`，不进入 commonMain。算法按星期几计算到周一的偏移，不依赖 locale 的首周规则。
- 在设置 `DAY_OF_WEEK` 前显式设置 `firstDayOfWeek = Calendar.MONDAY`，随后归一到当天 00:00。
- 单元测试覆盖 `Locale.US`、`Locale.CHINA`、周日/周一/跨月/跨年输入。

### 6.5 备份与迁移

- 设置页新增“导出备份文件”和“从文件导入备份”。
- 导入采用两阶段：先校验并暂存备份，再由用户确认执行 `restore()`；不得导入后直接覆盖实时数据库。
- `shareBackup()` 改为返回可观察结果，UI 显示成功、取消或失败。
- iOS 恢复成功后显示不可关闭的完成遮罩，引导用户重启应用；重启前禁止继续操作内存仓库。
- 迁移前备份先执行 `PRAGMA wal_checkpoint(TRUNCATE)`；checkpoint 失败则跳过文件复制并记录非致命诊断，绝不生成可能不一致的备份。

### 6.6 无障碍与 UI 正确性

- 使用 Accessibility Scanner 与 Compose semantics instrumentation 定位 6 个 Error；修复前记录控件、尺寸、颜色和语义。
- 所有可点击控件最小触控区域为 48dp；装饰图标使用 `contentDescription = null`，操作图标提供可读标签。
- 修复 `#CF9B34` / `#ECE6E3` 对应实际组件，统一进入主题 token，修复后对比度达到 WCAG AA。
- Canvas 图表增加数据摘要 semantics；进度条增加范围与当前值语义。
- 修正 `headlineSmall` / `headlineMedium` 字阶；无限动画响应系统减弱动效设置。
- 三个流水/商店列表补齐稳定 key。
- UI Flow 收集迁移到 `collectAsStateWithLifecycle`；`ChildHomeScreen` 使用 `rememberAppDate()` 并缓存带参 Flow。
- 移除设置页过时 `partialTranslationNote`，补充版本号和隐私说明入口。

### 6.7 Crashlytics / Performance

- 新增 common `DiagnosticsReporter` 接口，Android 与 iOS 分别实现。
- 只有现有 usage-data 偏好开启时才初始化 Crashlytics/Performance；关闭时停止采集并禁止非致命上报。
- Crashlytics 只记录异常类型、净化后的堆栈、版本、设备和抽象阶段；禁止记录姓名、任务标题、错题文本、文件路径、URI 和备份内容。
- 迁移、备份、恢复失败通过统一非致命诊断入口上报。
- Performance trace 限定为应用启动、孩子首页、任务列表、备份恢复四类。
- SDK 初始化失败不得阻止应用启动。

### 6.8 R8 与发布加固

- Release 开启 `isMinifyEnabled = true` 与 `isShrinkResources = true`。
- 新增最小化 ProGuard keep 规则，仅覆盖 Room、kotlinx.serialization、Firebase、备份信封和平台桥接。
- Release 构建上传 mapping；iOS 上传 dSYM。
- 开启 R8 后必须回归备份导入、家庭同步、Room、通知深链和签名安装包。
- 发布证据清单记录 commit、APK SHA-256、matrix URL、设备、locale、结果和时间；release workflow 验证清单与当前 commit/APK 一致。
- 发布前增加全历史 secret scan，扫描不到 token 模式才允许继续。

## 7. 数据流与错误处理

- 所有文件写入采用唯一临时文件 + 原子移动；失败时清理临时文件。
- 相机/文件请求具备 TTL 和一次性消费语义，重复回调不得重复交付。
- 备份导入失败保留当前实时数据库与旧备份；恢复失败沿用现有 `.bak` 回滚。
- 权限拒绝、取消、超时、存储不可用均返回明确状态，不静默丢失。
- Crashlytics/Performance 上报失败只记录本地净化诊断，不影响业务。
- 任何新增用户文案必须进入现有 Strings 注册表并通过 i18n 闸门。

## 8. 测试架构

### 8.1 层次

1. **Common/JVM**：导航 Saver、备份信封、隐私门控、错误映射；`java.util.Calendar` 周报 helper 放 `androidMain` 并在 `androidUnitTest` 验证。
2. **Android instrumentation**：真实 Room/SQLite/文件、Activity recreation、进程死亡、权限、AlarmManager、通知、相机/文件选择。
3. **Compose UI instrumentation**：48dp 触控、semantics、字体缩放、深色、减弱动效、列表 key、跨午夜。
4. **Firebase Test Lab**：Pixel 5/API 30 与 Pixel/API 34；Robo smoke + 关键 instrumentation；保留 logcat、XML、截图和 APK 哈希。
5. **iOS**：Kotlin/Native 三目标编译、framework link、模拟器构建；真机与签名归档为环境阻塞项。

### 8.2 每批必跑闸门

```bash
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
export ANDROID_HOME="C:/Users/xuany/AppData/Local/Android/Sdk"
export GRADLE_USER_HOME="D:/gradle-home"

./gradlew :composeApp:testDebugUnitTest --rerun-tasks --console=plain
./gradlew :composeApp:assembleDebug --console=plain
./gradlew :composeApp:assembleDebugAndroidTest --console=plain
./gradlew :composeApp:lintDebug --console=plain
python scripts/analytics_call_sites.py
python scripts/i18n_storage_boundary.py
python scripts/tests/i18n_storage_boundary_selftest.py
python scripts/i18n_template_diff.py
python scripts/i18n_template_diff.py --branch
PYTHONIOENCODING=utf-8 python scripts/tests/i18n_template_diff_selftest.py
python scripts/tests/no_duplicate_approval_api.py
python scripts/tests/no_duplicate_approval_api_selftest.py
```

### 8.3 最终复测

- 全量 connected instrumentation；无设备时使用 Firebase Test Lab，但必须记录实际 Orchestrator 连接证据。
- `lintVitalRelease` 与 `assembleRelease`，验证 R8、序列化、Room、备份和通知。
- APK 内部版本、权限、组件、签名 lineage 与 SHA-256。
- 深色、1.5x/2.0x 字体、减弱动效、API 33+ 权限拒绝、进程死亡矩阵。
- iOS 编译与模拟器 CI 在授权推送后执行；当前只准备命令与检查清单。

## 9. 证据台账

台账位于 `.verify-v334/evidence-ledger.md`，每项包含：

- 发现 ID、优先级、声称行为。
- RED 命令、环境、结果和证据路径。
- 根因与修复文件。
- GREEN 命令、结果和证据路径。
- 最终状态与残余风险。
- 复测 matrix、APK 哈希、logcat/XML/截图路径。

批次未通过不得进入下一批；环境阻塞必须显式保留，不得用编译成功替代。

## 10. 发布准备与授权边界

验证完成后交付：

- 未提交 diff 与变更文件清单。
- 单元测试、静态闸门、lint、Release 构建报告。
- instrumentation/Test Lab 复测结果与失败项裁决。
- v3.3.4 APK 哈希、版本、权限与签名验证结果。
- iOS CI/真机待验证清单。
- 发布说明、版本历史候选条目和 Test Lab 证据清单。
- 建议的 commit/push/PR/合并/tag/Release/网站部署操作序列。

出现以下情况立即暂停并请求确认：

- 需要数据库破坏性迁移或删除历史审计数据。
- 需要新增签名密钥、修改密钥轮换 lineage 或触碰生产秘密。
- 需要 push、merge、tag、GitHub Release 或网站部署。
- 需要超出本规格的平台文件、隐私行为或产品范围。

## 11. 风险与缓解

| 风险 | 缓解 |
|---|---|
| 进程恢复引入重复回调或暂存泄露 | 一次性消费、原子结果文件、TTL 清理、重复回调测试 |
| 精确闹钟降级导致提醒延迟 | UI 明示、Doze/API 34 instrumentation、非精确降级测试 |
| 备份 UI 增加误覆盖风险 | 两阶段导入、确认弹窗、真实文件回滚测试 |
| WAL checkpoint 失败 | 跳过备份并记录，不复制不一致文件 |
| Crashlytics 泄露儿童数据 | 统一净化入口、静态调用审计、隐私开关测试 |
| R8 破坏序列化/Room | 最小 keep 规则、Release 设备回归、mapping 反混淆验证 |
| Test Lab 配额或 Orchestrator 未启用 | 保留上传包与表单，配额阻塞单列，logcat 验证实际 Orchestrator |
| Windows 无法证明 iOS 行为 | 明确 `ENVIRONMENT_BLOCKED`，授权推送后由 macOS CI 补证 |

## 12. 验收标准

- R-01 至 R-13 每项都有 RED/GREEN 或明确环境阻塞证据。
- P0 业务路径具备断言，不再依赖 Robo 点击成功。
- Firebase 无障碍 Error 清零；代表对比度达到 WCAG AA；核心操作具备可读 semantics。
- 备份导出/导入/恢复/回滚在真实文件与 SQLite 上通过。
- Crashlytics/Performance 在隐私开关关闭时不上报，在开启时仅上报净化数据。
- R8 Release 构建、lint、安装和核心业务回归通过。
- v3.3.4 四个版本位置一致，发布证据清单可验证。
- 未发生未经授权的 commit、push、tag、Release 或部署。
