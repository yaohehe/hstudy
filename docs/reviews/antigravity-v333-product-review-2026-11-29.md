# HStudy v3.3.3 产品与代码审查报告

> **审查日期**：2026-11-29  
> **分析基准**：`origin/main` (`305d49c969cc811dc7be35167647fcd0f544df70`，tag `v3.3.3`)  
> **工作区声明**：审查通过只读 Git 对象查询完成，未切换分支、未执行 `stash`/`commit`/`push`，未修改任何产品代码、测试或构建配置。当前本地工作区 `feature/v332-hardening` (`42f757d`) 与本地 `main` (`baec27a`) 均已过时，**不作为本报告结论依据**。

---

## 1. 执行摘要

HStudy v3.3.3 (`305d49c`) 在数据完整性、事务原子性、备份恢复校验、Android 返回键与通知深链、iOS 通知委托及迁移物理验证链上相比 v3.3.2 有了**跨越式加固**（相对 `42f757d` 共变更 210 个文件、新增 25,660 行，新增 40+ 个数据/并发/迁移/导航测试文件与多道 CI 静态闸门）。

尽管核心账本与数据底座已相当扎实，代码级静态审查仍在 `305d49c` 发现若干**直接影响稳定性、合规性与用户体验**的关键缺口：
1. **导航与进程重建断点**：[MainActivity.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/MainActivity.kt#L38) 已接入 `BackHandler`，但 [AppNavigator.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/navigation/AppNavigator.kt#L45) 仍使用 `remember` 而非 `rememberSaveable`，且 [CameraCaptureActivity.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/CameraCaptureActivity.kt#L26-L30) 与 [FilePickerActivity.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/FilePickerActivity.kt#L15-L19) 仍依赖进程级静态回调；系统杀进程重建后导航栈回退至 `RoleSelect`，外部拍照/选文件结果直接丢失。
2. **后台定时与合规风险**：[AndroidManifest.xml](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/AndroidManifest.xml#L17) 仍同时声明 `USE_EXACT_ALARM`（Google Play 对非核心闹钟/日历类应用上架必拒）；[WeeklyReportReceiver.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/WeeklyReportReceiver.kt#L33-L37) 在 `firstDayOfWeek == SUNDAY` 语言环境下（如英文系统周日 20:00 触发）计算 `weekStart` 会向后跳至**下周一**，导致周报统计全零。
3. **UI 状态生命周期与列表性能**：全工程 UI 无一处使用 `collectAsStateWithLifecycle`（[ChildHomeScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildHomeScreen.kt#L76-L132) 单屏同时挂载 15+ 个 `collectAsState`），且首页仍直接调用 `PointRepository.getTodayString()` 而未接入 v3.3.3 新增的 [RememberAppTime.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/time/RememberAppTime.kt#L47)；多处 `LazyColumn`（`ChildPointsScreen`、`ChildRewardStoreScreen`、`ParentPointsScreen`）的 `items(...)` 仍缺稳定 `key`。
4. **可观测性与发布安全网缺口**：工程仍未接入 Firebase Crashlytics / Performance，[composeApp/build.gradle.kts](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/build.gradle.kts#L125) 仍关闭 R8 混淆（`isMinifyEnabled = false`），且 [BackupHelper.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/BackupHelper.kt) 的 `shareBackup`/`importBackup` 跨设备全库传输能力在 UI 层**零调用点**，用户无法从界面导出或导入整库备份文件。
5. **产品体验与信息架构**：43 个路由采用纯 Hub-and-Spoke 卡片网格跳转，缺乏底部/侧边持久化主导航与统一“今日主线”聚合，儿童在高频打卡、错题拍照与多模块切换间返回层级偏深；无障碍语义覆盖严重不足（全 `ui/` 仅 65 处 `contentDescription`/`semantics`，其中 25 处为 `null`）。

---

## 2. 分析基准与证据口径

| 维度 | 说明 |
|---|---|
| **基准提交** | `origin/main` = `305d49c969cc811dc7be35167647fcd0f544df70`（tag `v3.3.3`，Merge PR #8） |
| **旧基准对照（仅作历史参考）** | 当前工作区 `feature/v332-hardening` (`42f757d`)；本地 `main` (`baec27a`, v3.1.1) |
| **代码读取方式** | `git show 305d49c:<path>`、`git grep -n ... 305d49c`、`git ls-tree -r --name-only 305d49c` |
| **证据分级口径** | **已修复**：`305d49c` 代码已落地对应保护与测试<br>**仍存在**：`305d49c` 代码中仍可静态复现的缺陷/风险<br>**待动态验证**：静态代码存在分支/机制，但需真机/模拟器/CI 实跑验证 |
| **限制披露** | 本次为纯静态只读审查，未在本地执行 Gradle 构建、Android/iOS 真机运行或 Firebase 控制台核查。 |

---

## 3. 此前 12 项发现复核表（基于 `origin/main` `305d49c`）

| # | 原发现摘要 | `305d49c` 状态 | `305d49c` 代码证据（文件:行号） | 复核说明与剩余风险 |
|---|---|---|---|---|
| 1 | Android 系统返回键未接入 `AppNavigator` | **已修复** | [MainActivity.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/MainActivity.kt#L38-L40) | 已通过 `BackHandler(enabled = navigator.backStack.size > 1) { navigator.popBackStack() }` 接入。剩余小缺口：普通弹窗（`AlertDialog`）未单独拦截时仍可能由页面状态自行处理。 |
| 2 | 进程重建导致导航栈、拍照/选文件回调丢失 | **仍存在** | [AppNavigator.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/navigation/AppNavigator.kt#L45)、[CameraCaptureActivity.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/CameraCaptureActivity.kt#L26-L30)、[FilePickerActivity.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/FilePickerActivity.kt#L15-L19) | `rememberAppNavigator` 仍用 `remember`；`CameraCaptureActivity`/`FilePickerActivity` 仍用静态 `callback`，进程被杀重建后直接 `finish()` 丢弃照片/文件。 |
| 3 | `IosNotificationScheduler.rescheduleAll` 异步删新竞态 + 缺 Delegate | **已修复** | [IosNotificationScheduler.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/iosMain/kotlin/com/hstudy/app/platform/IosNotificationScheduler.kt#L35-L120)、[iosApp.swift](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/iosApp/iosApp.swift#L7-L44) | `rescheduleAll` 已将 `reminders.forEach { schedule(it) }` 移入 completion handler 内，并引入 `NSLock` + `generation` 版本号；`iosApp.swift` 已在 `init()` 注册 `IOSNotificationDelegate`。**待真机动态验证**。 |
| 4 | `BackupHelper.restore()` 未重建 DB 实例 + 导入未校验文件头 | **已修复** | [BackupHelper.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/BackupHelper.kt#L44-L130)、[SqliteBackupValidator.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/SqliteBackupValidator.kt)、[DatabaseRestoreRecovery.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/local/DatabaseRestoreRecovery.kt) | 已引入 `SqliteBackupValidator`、`PREPARED`/`COMMITTED` 恢复日志与 `.bak` 回滚、`reopenDatabase()` 重建 Room。剩余缺口：UI 未接入 `shareBackup`/`importBackup`。 |
| 5 | `AndroidManifest.xml` 同时声明 `USE_EXACT_ALARM` 与 `SCHEDULE_EXACT_ALARM` | **仍存在** | [AndroidManifest.xml](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/AndroidManifest.xml#L17-L18) | 第 17 行仍声明 `USE_EXACT_ALARM`，Google Play 政策对非闹钟/日历类应用审核存在拒审风险。 |
| 6 | `WeeklyReportReceiver` 周日（周日为每周首日环境）`weekStart` 指向下周一 | **仍存在** | [WeeklyReportReceiver.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/WeeklyReportReceiver.kt#L33-L37) | 仍直接 `Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, Calendar.MONDAY) }`，未设置 `firstDayOfWeek = Calendar.MONDAY`。 |
| 7 | UI 全量使用 `collectAsState`、未 `remember` 带参 Flow、部分 `LazyColumn` 缺 `key` | **仍存在** | [ChildHomeScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildHomeScreen.kt#L76-L104)、[ChildPointsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildPointsScreen.kt#L168)、[ChildRewardStoreScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildRewardStoreScreen.kt#L133-L158)、[ParentPointsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentPointsScreen.kt#L209) | 全工程仍 0 处 `collectAsStateWithLifecycle`；`ChildHomeScreen` 仍未用 `rememberAppDate()`；3 个列表页面 `items(...)` 仍缺 `key`。 |
| 8 | iOS 事务降级直通（F-7）及并发写保护 | **已修复** | [DbTransactionRunner.ios.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/iosMain/kotlin/com/hstudy/app/data/local/DbTransactionRunner.ios.kt#L6-L14) | iOS 已改用 `database.useWriterConnection { it.immediateTransaction { block() } }` 实现真事务；新增 `PointApprovalConcurrencyTest`、`SpendPointsConcurrencyTest`、`MandatoryPenaltyConcurrencyTest` 等。 |
| 9 | 缺少 Crashlytics / Performance 且 Release 关闭 R8 混淆 | **仍存在** | [composeApp/build.gradle.kts](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/build.gradle.kts#L125) | 无 Crashlytics/Performance 依赖；`release` 仍为 `isMinifyEnabled = false`。 |
| 10 | `exportSchema = false` 且缺真实迁移测试；`MigrationSafetyHelper` 未备份 `-wal` | **部分修复** | [AppDatabase.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/local/AppDatabase.kt#L36)、[MigrationSafetyHelper.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/local/MigrationSafetyHelper.kt#L73) | `exportSchema = true`（已生成 `12/13/14.json`）并新增 `PhysicalMigrationChainTest`、`MigrationV13To14Test`；但 `MigrationSafetyHelper.backupIfExists()` 仍仅复制主 `.db` 文件，未处理 `-wal`/`-shm`。 |
| 11 | Android 13+ 通知权限拒绝后无引导 | **仍存在** | [MainActivity.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/MainActivity.kt#L23-L34) | 仍为 `/* 拒绝时静默降级 */`，设置页/提醒开关无权限状态检查与系统设置引导。 |
| 12 | 缺 Compose UI 测试与 iOS 真机签名交付流水线 | **部分修复** | [.github/workflows/release.yml](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/.github/workflows/release.yml#L82-L111) | 新增 `AndroidBackAndDeepLinkTest` 等多组测试；但 `release.yml` 的 `ios-release` 仍仅产出未签名模拟器 `.app` 压缩包（`CODE_SIGNING_ALLOWED=NO`），真机签名交付仍需本地 Xcode 归档。 |

---

## 4. 大功能与界面体验逐项审查

### 4.1 角色选择与家长密码门
- **主要文件**：[RoleSelectScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/role/RoleSelectScreen.kt)、[AppNavGraph.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/navigation/AppNavGraph.kt#L233-L287)
- **现有优点**：采用平板双栏 / 手机单栏自适应布局（`WindowWidthSizeClass`），双渐变色大卡片区分家长与孩子入口，`bouncyClickable` 提供即时按压反馈；密码校验已通过 `ParentPasswordHasher` 升级为平台哈希校验。
- **信息架构问题**：`RoleSelect` 是唯一的冷启动落地页（[App.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/App.kt#L102)），每次重启或进程重建都必须重新点选角色，缺少“记住常用角色直接进入（仅切入家长时弹密码）”的便捷路径。
- **交互流程断点**：密码门弹窗（`AppNavGraph.kt:254-287`）缺少“显示/隐藏密码”切换按钮，也缺少“忘记密码”兜底说明（若家长遗忘密码，目前界面无重置指引）。
- **空/加载/错误状态**：密码错误时有内联 `pwdError` 提示；`hasParentPassword.first()` 在协程内异步读取，极端慢存储下点击家长卡片会有短暂无 loading 延迟。
- **儿童易用性 & 家长效率**：儿童大卡片易识别；家长每次从孩子端切回家长端都要先退到 `RoleSelect` 再输密码，操作略繁琐。
- **视觉一致性问题**：`RoleSelectScreen.kt:38-47` 存在两处无限循环动画（`emblemOffset`、`starScale`），未响应系统减弱动态效果偏好。
- **可落地改进**：① 为密码输入框增加“明文切换图标”及输入回车直接提交（`KeyboardActions(onDone)`）；② 记住上次角色（孩子端可直达，家长端默认需密码门保护）；③ 增加 `semantics` 角色按钮标签。
- **优先级 / 工作量**：P2 / 1 人天
- **验收标准**：输入密码后按键盘 Done 可直接验证进入；点击眼睛图标可切换密码可见性；重启 App 可按记忆角色恢复（家长端仍受密码门保护）。

### 4.2 孩子首页（ChildHomeScreen）
- **主要文件**：[ChildHomeScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildHomeScreen.kt)
- **现有优点**：包含积分 Hero 区、今日进度、连续打卡里程碑/周挑战领奖防连击互斥（`BonusClaimGuard`）、学习评分、4 步学习引导流程及家长设置导入入口，功能闭环完整。
- **信息架构问题**：单页堆叠过深（1,000+ 行，涵盖积分、打卡、作业、里程碑、周挑战、评分、心愿、错题、4 步学习引导、家庭同步导出/导入），首屏重点被稀释，孩子打开首页需要长距离滚动才能触达所有功能入口。
- **交互流程断点**：`ChildHomeScreen.kt` 未使用 `rememberAppDate()`，跨午夜停留首页不会自动刷新 `today`；15+ 个 `collectAsState` 直接裸调 Repository 方法，局部状态刷新易触发全页重组。
- **空/加载/错误状态**：无任务/无心愿/无错题时卡片内联文案完整；同步导入通过 `SnackbarHost` 展示成功/失败结果。
- **儿童易用性 & 家长效率**：鼓励语随进度动态变化，契合儿童心理；但缺少单一“继续今日学习”主 CTA。
- **视觉一致性问题**：过多不同颜色容器卡片与 Emoji 混排，视觉层次较平；M3 已移除呼吸缩放动画，但页面内仍存在较多局部间距与圆角差异。
- **可落地改进**：① 拆分“今日核心（积分 + 今日必做 + 1 个主 CTA）”与“工具/成长/兑换”至底部 `NavigationBar` 分页；② 引入 `rememberAppDate(clock)` 与 `remember(today)` 缓存 Flow；③ 精简首页至 ≤4 个核心模块。
- **优先级 / 工作量**：P1 / 3 人天
- **验收标准**：首屏无需滚动即可看到“可用积分 + 今日进度 + 开始任务/专注主 CTA”；跨午夜自动刷新今日完成数；重组计数较现状下降 50%+。

### 4.3 任务布置 / 编辑 / 打卡 / 完成证明
- **主要文件**：[ParentAssignTaskScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentAssignTaskScreen.kt)、[ParentTaskManageScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentTaskManageScreen.kt)、[ParentTaskEditScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentTaskEditScreen.kt)、[ParentTaskTemplateScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentTaskTemplateScreen.kt)、[ChildTaskListScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildTaskListScreen.kt)、[ChildProofCaptureScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/proof/ChildProofCaptureScreen.kt)、[ParentProofReviewScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/proof/ParentProofReviewScreen.kt)
- **现有优点**：支持任务模板一键导入、频率/必须任务配置、普通打卡与拍照证明打卡分离、拒绝态卡提供明确的“重新打卡”引导钮（`ChildTaskListScreen.kt:439`），且删除任务会级联清理关联日程与提醒（v3.3.3 `TaskDeleteReminderTest` 覆盖）。
- **信息架构问题**：家长端拆分为“布置今日任务”、“任务管理”、“任务模板”三个独立页面，家长首次配置常需在三者间反复跳转。
- **交互流程断点**：在 `ChildProofCaptureScreen` 调用系统相机拍照期间若发生 Android 进程重建（`CameraCaptureActivity.kt:26`），照片回调丢失导致孩子需重拍；部分编辑表单未配置 `ImeAction.Next/Done`。
- **空/加载/错误状态**：`ChildProofCaptureScreen.kt:131` 提交时显示 `CircularProgressIndicator` 防连击；无照片时显示 `emptyPhotoHint`。
- **儿童易用性 & 家长效率**：待审/已通过/已拒绝三态标签清晰；家长端“布置今日任务”与“任务管理”合并 Tab 可显著提升效率。
- **视觉一致性问题**：`ChildTaskListScreen` 列表项信息（分类、分值、频率、状态徽章、按钮）在窄屏小字号下尚可，开启大字体缩放时右侧操作按钮易挤压标题换行。
- **可落地改进**：① 修复 `CameraCaptureActivity` 进程重建照片路径持久化；② 将家长任务相关入口整合为统一分段 Tab 页；③ 为表单增加键盘 `ImeAction` 焦点流转。
- **优先级 / 工作量**：P0（相机恢复）/ P2（入口整合） / 1.5 人天
- **验收标准**：开启“不保留活动”后在 `ChildProofCaptureScreen` 拍照返回，照片仍正确回填预览框；表单支持键盘连续跳转。

### 4.4 积分审批 / 罚分 / 撤销
- **主要文件**：[ParentApprovalScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentApprovalScreen.kt)、[ParentPointsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentPointsScreen.kt)、[ChildPointsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildPointsScreen.kt)
- **现有优点**：单条/批量审批（`approveAllAndAward`）与撤回（`revokeApproval`）均已通过 DB 事务原子化保护（Android + iOS），二次确认对话框清晰披露分值变化，拒绝重复扣分/超额扣分（五大不变量测试覆盖）。
- **信息架构问题**：家长端同时存在 `ParentApproval`（审批待办）与 `ParentPoints`（手动奖惩与流水），两个页面职责高度相关但入口分离。
- **交互流程断点**：`ParentPointsScreen.kt:209` 与 `ChildPointsScreen.kt:168` 的分组流水 `items(sectionRecords)` 缺少 `key = { it.id }`；大批量流水滚动或撤回单条记录时整个分组列表发生位置重算。
- **空/加载/错误状态**：待审列表与历史列表均有独立空状态文案与说明；撤回终态（如积分已消耗不足扣回）有明确的保守拒绝提示（`revokeTerminalMessage`）。
- **儿童易用性 & 家长效率**：家长端置顶“全部通过 (+M分)”极大提升批量审核效率；孩子端可清晰区分“可用余额”与“待审批积分（不计入余额）”。
- **视觉一致性问题**：流水列表以 Emoji + 文本为主，正负分值颜色区分清晰，但缺少按月/按类型筛选芯片。
- **可落地改进**：① 为 `ChildPointsScreen` 和 `ParentPointsScreen` 的 `items(sectionRecords)` 补充 `key = { it.id }`；② 为积分流水增加类型筛选（收入/支出/罚分）。
- **优先级 / 工作量**：P1 / 0.5 人天
- **验收标准**：补齐 `key` 后增删流水项无整表闪烁；支持按收支类型过滤流水记录。

### 4.5 奖励商店 / 幸运抽奖 / 心愿存钱罐
- **主要文件**：[ChildRewardStoreScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildRewardStoreScreen.kt)、[ChildLuckyDrawScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildLuckyDrawScreen.kt)、[ChildWishGoalScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/wish/ChildWishGoalScreen.kt)、[ParentRewardManageScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentRewardManageScreen.kt)、[ParentWishGoalManageScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/wish/ParentWishGoalManageScreen.kt)
- **现有优点**：奖励商店支持“可兑换横幅提示”（`bannerAffordable`），心愿存钱罐支持孩子提心愿 + 家长审批 + 积分存入/提取，幸运抽奖增加儿童趣味激励。
- **信息架构问题**：奖励商店、幸运抽奖、心愿存钱罐同属“积分消费与激励”，但分散在 3 个独立路由中，孩子难以直观对比“攒心愿 vs 立即兑换 vs 抽奖”。
- **交互流程断点**：`ChildRewardStoreScreen.kt:133`（`items(catRewards.chunked(perRow))`）和 `158`（`items(exchanges.take(10))`）缺少 `key`；且使用 `chunked` 手动模拟网格而非 `LazyVerticalGrid`，破坏回收复用效率。
- **空/加载/错误状态**：奖励为空或积分不足时禁用兑换按钮并给出差额提示。
- **儿童易用性 & 家长效率**：心愿进度条直观激励儿童攒分；家长端预设奖励目录（`RewardPresetCatalog`）减少冷启动录入成本。
- **视觉一致性问题**：抽奖转盘与商店卡片风格较协调，需注意 `spendPoints` 并发连击保护已在 `SpendPointsConcurrencyTest` 覆盖。
- **可落地改进**：① 为 `ChildRewardStoreScreen` 补充稳定 `key`（或改用 `GridCells` / 固定行 key）；② 在商店顶部增加“前往心愿存钱罐 / 幸运抽奖”快捷切换胶囊。
- **优先级 / 工作量**：P1 / 0.5 人天
- **验收标准**：`ChildRewardStoreScreen` 列表项均有唯一 `key`；快速切换与滚动无掉帧。

### 4.6 错题本（新增 / 详情 / 复习 / 家长查看）
- **主要文件**：[ChildMistakeListScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/mistake/ChildMistakeListScreen.kt)、[ChildMistakeAddScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/mistake/ChildMistakeAddScreen.kt)、[ChildMistakeDetailScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/mistake/ChildMistakeDetailScreen.kt)、[ParentMistakeReviewScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/mistake/ParentMistakeReviewScreen.kt)
- **现有优点**：完整落地艾宾浩斯间隔复习（1/2/4/7/15/30 天），详情页按科目提供 15 条举一反三引导问题，拍照存盘路径持久且支持全屏查看大图（`PhotoViewerScreen`）；`ChildMistakeAddScreen` 已使用 `rememberSaveable` 保存表单草稿。
- **信息架构问题**：错题本是核心高频模块，当前必须从首页进入二级列表再进详情，且与“每日复习提醒”深链结合后（v3.3.3 已支持通知路由跳转）体验显著提升，但新增页表单字段较多（标题、题干、错因、错误类型、正确解法、学科、拍照）。
- **交互流程断点**：拍照调用 `CameraCaptureActivity` 在进程重建时仍丢照片；`ChildMistakeAddScreen` 多行输入表单未配置 `ImeAction.Next` 与自动滚动定位，软键盘遮挡底部保存按钮时需手动收起键盘再点保存。
- **空/加载/错误状态**：列表按学科/掌握状态筛选均有空状态引导。
- **儿童易用性 & 家长效率**：举一反三提问有效防止儿童机械抄题；家长在 `ParentMistakeReviewScreen` 可直接查看薄弱学科分布与未掌握清单。
- **视觉一致性问题**：`ChildMistakeListScreen` 列表项已带 `key = { it.id }`，卡片信息密度适中。
- **可落地改进**：① 为新增错题表单增加 `imePadding()` + `ImeAction.Next`；② 允许仅拍照 + 选学科快速录入（标题可自动生成如“数学错题 11-29”），降低低龄儿童打字门槛。
- **优先级 / 工作量**：P1 / 1 人天
- **验收标准**：软键盘弹出时不遮挡主保存按钮；支持不填长文本仅拍照+选科一键保存错题。

### 4.7 番茄钟 / 专注训练 / 记忆训练 / 每日计划
- **主要文件**：[ChildPomodoroScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/focus/ChildPomodoroScreen.kt)、[PomodoroTimer.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/common/PomodoroTimer.kt)、[ChildFocusTrainingScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/focus/ChildFocusTrainingScreen.kt)、[ChildMemoryTrainingScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/focus/ChildMemoryTrainingScreen.kt)、[ChildDailyPlanScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/focus/ChildDailyPlanScreen.kt)
- **现有优点**：番茄钟具备持久化会话恢复（`PomodoroSessionState`、`PomodoroFocusSettlement`），支持专注前 4s 吸气/4s 呼气引导、专注后科学休息建议、屏幕常亮（`PlatformKeepScreenOn`）与进行中通知/震动提示；`ChildDailyPlanScreen` 已接入 `rememberAppDate(clock)` 实现跨午夜刷新。
- **信息架构问题**：时间规划下拆为番茄钟、舒尔特方格专注训练、记忆训练、每日计划、专注统计 5 个独立页面，入口分散。
- **交互流程断点**：Android 端仅依赖 `Activity` 存活或会话时间戳恢复，若用户在后台长期专注未在前台保持计时器服务（ForegroundService），到点时仅靠本地时间差结算而无后台倒计时闹钟响铃提醒（除非调度了额外系统提醒）。
- **空/加载/错误状态**：番茄钟空闲/呼吸/专注/休息/待继续 5 态流转清晰；专注统计有空状态提示。
- **儿童易用性 & 家长效率**：呼吸引导圆圈与舒尔特方格交互友好，适合儿童建立专注仪式感。
- **视觉一致性问题**：整体采用 M3 Tertiary（星空青蓝）色调，与首页暖橙形成良好功能区隔。
- **可落地改进**：启动番茄钟时自动注册一条一次性本地到期提醒（`ScheduledReminder`），结束或提前取消时同步取消，确保锁屏/后台到点能响铃通知。
- **优先级 / 工作量**：P1 / 1 人天
- **验收标准**：开启 25 分钟番茄钟后锁屏或切后台，到点收到系统本地通知且切回 App 正确进入结算状态。

### 4.8 日程与通知
- **主要文件**：[ParentScheduleManageScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/schedule/ParentScheduleManageScreen.kt)、[ChildScheduleTimelineScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/schedule/ChildScheduleTimelineScreen.kt)、[AndroidNotificationScheduler.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/AndroidNotificationScheduler.kt)、[IosNotificationScheduler.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/iosMain/kotlin/com/hstudy/app/platform/IosNotificationScheduler.kt)
- **现有优点**：v3.3.3 已支持通知点击深链路由（Android `handleNotificationIntent` + iOS `IOSNotificationDelegate.didReceive`），日程支持关联任务引导打卡，iOS `IosNotificationScheduler` 引入了 `generationLock` 与持久化 generation 消除异步清理竞态，支持按星期几分别调度。
- **信息架构问题**：家长端配置日程后，若关联了任务被删除，v3.3.3 已自动清理日程和闹钟，但未在界面提示受影响的日程。
- **交互流程断点**：① Android `AndroidManifest.xml:17` 仍声明 `USE_EXACT_ALARM`（存在 Google Play 拒审风险）；② Android 13+ 拒绝 `POST_NOTIFICATIONS` 后全程无感知（`MainActivity.kt:20`）；③ iOS 通知未进行真机交付验证（CI 仅跑模拟器）。
- **空/加载/错误状态**：`ChildScheduleTimelineScreen` 支持实时当前时间高亮（`rememberAppTime(clock)`），无日程时展示引导空态。
- **儿童易用性 & 家长效率**：时间轴按当前时间自动标示过去/现在/未来，儿童极易理解当前时段该做什么。
- **视觉一致性问题**：时间轴竖线与节点颜色对齐 M3 规范。
- **可落地改进**：① 移除 `USE_EXACT_ALARM`，在设置/日程页增加“通知权限 & 精确闹钟权限状态条 + 一键去系统设置”；② 在 iOS 真机上完成前台/锁屏/点击深链 3 场景验收。
- **优先级 / 工作量**：P0（移除 `USE_EXACT_ALARM` 与权限引导） / 1 人天
- **验收标准**：`AndroidManifest.xml` 无 `USE_EXACT_ALARM`；关闭通知权限后日程页顶部显示黄色警告条并可点击跳转系统应用通知设置。

### 4.9 周报 / 成长报告 / 家长驾驶舱与统计
- **主要文件**：[ParentDashboardScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentDashboardScreen.kt)、[GrowthReportScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/report/GrowthReportScreen.kt)、[WeeklyTrackerScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/weekly/WeeklyTrackerScreen.kt)、[WeeklyReportReceiver.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/WeeklyReportReceiver.kt)、[Chart.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/Chart.kt)
- **现有优点**：`ParentDashboardScreen` 接入 M3 `ChartPalette`，7 日趋势折线图清晰区分“已结算”与“待审预估”双曲线；v3.3.3 新增 `ReportDao` 与 `ReportHistoryTest`、`WeeklyTrackerHistoryTest` 保障历史周期统计准确性；`ParentHomeScreen` 采用“紧急待办 → Daily Pulse → 分组功能台”三层结构。
- **信息架构问题**：`ParentDashboard`、`ParentWeeklyReport`、`ParentGrowthReport`、`ChildEfficiencyReport`、`ChildFocusStats` 5 个报告页相互独立，指标口径（如周打卡率、专注时长）分散在不同屏幕。
- **交互流程断点**：[WeeklyReportReceiver.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/WeeklyReportReceiver.kt#L33-L37) 在 `firstDayOfWeek == SUNDAY` 环境下周日触发时 `weekStart` 指向下周一，导致每周日 20:00 推送的周报统计恒为 0。
- **空/加载/错误状态**：图表在无数据时应显示平滑基线与“暂无数据”提示，避免空坐标系误导。
- **儿童易用性 & 家长效率**：`ParentHome` 紧急待办区让家长打开 App 第一眼即可直达审批。
- **视觉一致性问题**：`ParentDashboardScreen.kt:235` 自绘 `Canvas` 折线图在超小屏上 X 轴日期标签可能偏密。
- **可落地改进**：① 修复 `WeeklyReportReceiver` 的 `firstDayOfWeek = Calendar.MONDAY`；② 为 `Canvas` 折线图补充 `semantics` 文本摘要（供读屏器播报 7 日趋势）。
- **优先级 / 工作量**：P1 / 0.5 人天
- **验收标准**：`Locale.US` 周日 20:00 单测下 `weekStart` 准确落在本周一 00:00；读屏器聚焦图表时可朗读本周总计/趋势摘要。

### 4.10 习惯挑战 / 成就 / 学习宠物 / 每日目标
- **主要文件**：[ChildHabitChallengeScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/habit/ChildHabitChallengeScreen.kt)、[ChildAchievementsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildAchievementsScreen.kt)、[ChildPetScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/pet/ChildPetScreen.kt)、[ChildDailyTargetScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/target/ChildDailyTargetScreen.kt)
- **现有优点**：习惯打卡支持同日幂等与撤销，宠物喂养/场景购买已有 `PetScreenDoubleClickTest` 与 `PetScenePurchaseDao` 原子化保护，每日学习目标支持睡前反思记录。
- **信息架构问题**：激励反馈分散在成就、宠物、习惯挑战、每日目标四个孤立页面，缺少“完成任务 → 宠物成长/成就解锁”的即时跨模块联动反馈（如弹窗或顶栏微动效）。
- **交互流程断点**：暂无明显阻断，宠物连击已受保护。
- **空/加载/错误状态**：各页均有完整的空态指引与鼓励文案。
- **儿童易用性 & 家长效率**：宠物与成就系统对低龄儿童吸引力强；家长端无单独查看宠物/成就入口，属合理边界。
- **视觉一致性问题**：大量使用 Emoji 承担图形视觉（宠物、场景、成就徽章），在不同系统（Android 厂商定制 Emoji vs Apple Emoji）渲染差异较大。
- **可落地改进**：在核心关键里程碑（如宠物升级、首次解锁成就）增加统一的轻量庆祝横幅或矢量徽章资源替换关键大尺寸 Emoji。
- **优先级 / 工作量**：P2 / 1.5 人天
- **验收标准**：关键里程碑徽章在 Android/iOS 上视觉一致且具备 `contentDescription`。

### 4.11 家庭同步（Manual File Sync）
- **主要文件**：[FamilySyncHelper.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/sync/FamilySyncHelper.kt)、[FamilySyncExportShareButton.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/sync/FamilySyncExportShareButton.kt)、[ParentSettingsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt#L230-L335)
- **现有优点**：v3.3.3 将“导出”与“系统分享”结果严格分离呈现（`sharePresented`/`shareCompleted`/`shareCancelled`/`shareFailed`），避免把调起分享面板误报为对方已接收；家长端可查看孩子导入后的快照时间戳（`exportedAt` 与 `preferencesSampledAt`），诊断文案经 `SyncDiagnosticAdapter` 本地化。
- **信息架构问题**：功能定位已诚实更名为“手动文件同步”，但操作仍需用户手动导出 JSON → 微信/AirDrop 发送 → 另一端文件选择器导入，双设备协同成本高。
- **交互流程断点**：导入校验失败时仅通过短时 `Snackbar` 展示错误，若错误信息较长用户来不及阅读即消失。
- **空/加载/错误状态**：`isTransferring` 禁用按钮防并发，加载态清晰。
- **儿童易用性 & 家长效率**：孩子首页保留同步按钮占用了一定首页空间；家长需多次点击进入设置页才能查看进度。
- **视觉一致性问题**：操作指引卡片采用 `surfaceVariant` 嵌套在卡片内，层次合理。
- **可落地改进**：导入失败改为可关闭的卡片内联错误条或弹窗，完整展示原因与解决建议（例如“请选择 `progress_report.json` 而非 `control_config.json`”）。
- **优先级 / 工作量**：P2 / 0.5 人天
- **验收标准**：导入格式错误或类型不匹配的文件时，界面保留清晰的可读错误说明直到用户关闭。

### 4.12 备份与恢复（Backup & Restore）
- **主要文件**：[BackupHelper.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/BackupHelper.kt)、[SqliteBackupValidator.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/SqliteBackupValidator.kt)、[ParentSettingsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt#L155-L228)
- **现有优点**：底层 `BackupHelper` 在 v3.3.3 达到生产级安全标准：`VACUUM INTO` 唯一临时文件 + `SqliteBackupValidator` 校验 + `atomicMove` + `PREPARED`/`COMMITTED` 恢复日志崩溃回滚。
- **信息架构 & 交互流程断点（重要）**：`BackupHelper` 已实现跨设备 Base64 JSON 传输的 `shareBackup()`（`BackupHelper.kt:132`）和 `importBackup()`（`BackupHelper.kt:152`），但 **[ParentSettingsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt#L155-L228) 仅调用了 `backup()` 和 `restore()`，`shareBackup()` 与 `importBackup()` 在全 UI 层零调用点！** 这导致用户在设置页看到的说明（“换新手机或重装后恢复”）在换机/卸载重装场景下实际上**无法通过界面导出/导入整库备份**。
- **空/加载/错误状态**：`hasBackup()` 控制恢复按钮启用状态；恢复前有不可撤销确认弹窗；iOS 不支持自重启时通过 `restartApp()` 返回 `false` 后弹 Snackbar 提示手动重启（`ParentSettingsScreen.kt:212-215`）。
- **可落地改进**：① 在 `ParentSettingsScreen` 的“数据备份与恢复”卡片补齐“导出备份文件（分享）”与“从文件导入备份”两个按钮（接入 `BackupHelper.shareBackup` / `importBackup`）；② iOS 恢复成功后改用不可取消模态弹窗提示“请关闭并重新打开 App 以完成恢复”，防止用户继续操作内存状态。
- **优先级 / 工作量**：P1 / 1 人天
- **验收标准**：用户在设置页可完成“备份 → 导出分享 → 卸载/另一台设备导入备份 → 恢复”完整闭环。

### 4.13 设置（ParentSettingsScreen）
- **主要文件**：[ParentSettingsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt)
- **现有优点**：结构清晰分块（家长密码、数据备份与恢复、手动文件同步、语言切换、分享使用数据开关），分析开关文案与行为严格遵守关闭即不调 SDK 的隐私边界。
- **信息架构问题**：缺少“应用版本号展示”、“通知/精确闹钟权限诊断”、“帮助与新手引导入口”以及“隐私政策说明入口”。
- **交互流程断点**：[ParentSettingsScreen.kt:387](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt#L387) 在英文态下仍渲染 `partialTranslationNote`（提示界面未完全翻译），但 W9 阶段已完成 46 张文案表的全量双语化，该提示已过时且会误导英文用户。
- **可落地改进**：① 移除或更新过时的 `partialTranslationNote`；② 底部增加版本信息展示与权限状态诊断区。
- **优先级 / 工作量**：P2 / 0.5 人天
- **验收标准**：英文模式下不再显示误导性的“部分未翻译”提示；设置页底部准确显示 `versionName (versionCode)`。

### 4.14 双语与新手引导
- **主要文件**：[App.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/App.kt)、[PresetRegistry.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/i18n/PresetRegistry.kt)、[Plurals.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/i18n/Plurals.kt)
- **现有优点**：双语架构极其严谨——存储层保持 Canonical 中文值不变，渲染层通过 `LocalStrings` + `PresetRegistry` 统一译出；启动语言快照避免首帧闪屏；4 道 CI 静态闸门死守边界与逐字节等价。
- **信息架构问题 & 交互流程断点**：工程**缺少专门的首次使用新手引导（Onboarding）**。`ParentHome` 虽然有“快速配置助手”卡片提示是否已建奖励/心愿/日程，但对于初次安装的家长，面对 15+ 个功能入口和儿童端 20+ 个子页面，仍缺乏 3 步式引导流程（设密码 → 选/建首批任务与奖励 → 开启每日提醒）。
- **可落地改进**：在首次打开家长端或所有预设为空时，提供可跳过的 3 步轻量向导卡片，串联密码设置、模板任务导入与提醒权限授权。
- **优先级 / 工作量**：P2 / 2 人天
- **验收标准**：全新安装进入家长端可看到 3 步初始化向导，完成后不再打扰，可随时从设置页重新打开。

---

## 5. 界面与设计系统审查

1. **底部/侧边导航与页面层级**：全工程 43 个路由（[Screen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/navigation/Screen.kt)）中 **0 处使用 `NavigationBar`、`NavigationRail` 或 `BottomAppBar`**。完全依赖首页网格跳转二级页面，导致儿童与家长在高频模块（首页 / 任务 / 错题 / 专注 / 商店）之间切换必须频繁返回上一级，层级效率偏低。建议引入 `NavigationBar`（手机）/`NavigationRail`（平板）承载 4~5 个核心 Tab。
2. **首页信息密度与主要 CTA**：`ChildHomeScreen` 与 `ParentHomeScreen` 均通过长滚动单页承载大量卡片，信息密度偏高。家长端在 v3.3 W4 重构后建立了三层结构（紧急待办 → Daily Pulse → 分组台），已明显优于儿童端；儿童端急需收敛为“今日积分 + 今日进度 + 1 个主 CTA（去打卡/继续专注）”。
3. **表单与键盘**：`ChildMistakeAddScreen`、`ParentTaskEditScreen`、`ParentRewardEditScreen` 等表单页面普遍缺少统一的 `KeyboardOptions(imeAction = ImeAction.Next/Done)` 与 `imePadding()` 联动，长表单在 Android 软键盘弹出时底部操作按钮易被遮挡。
4. **列表可扫描性与性能**：`ChildTaskListScreen`、`ChildMistakeListScreen`、`ParentApprovalScreen` 等已补齐 `key = { it.id }`；但 [ChildPointsScreen.kt:168](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildPointsScreen.kt#L168)、[ChildRewardStoreScreen.kt:133/158](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildRewardStoreScreen.kt#L133)、[ParentPointsScreen.kt:209](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentPointsScreen.kt#L209) 仍缺失 `key`。
5. **图表可读性**：[Chart.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/Chart.kt) 与 [ParentDashboardScreen.kt:235](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentDashboardScreen.kt#L235) 统一了 M3 图表色板并区分双曲线，但原生 `Canvas` 图表缺乏点击数据点气泡（Tooltip）与空数据基线提示。
6. **深浅色与动态色**：[Theme.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/Theme.kt) 与 [Color.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/Color.kt) 的暖橙/竹绿/青蓝 M3 语义色板与暗色反转角色（`inverseSurface`/`inversePrimary`）经过严格 WCAG 对比度实算，质量很高；未启用 Android 12+ `dynamicColor` 属刻意保留儿童品牌识别度。
7. **响应式布局**：[WindowSize.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/WindowSize.kt) 按 M3 官方断点（600dp / 840dp）提供 `Compact` / `Medium` / `Expanded`，配合 `ResponsiveContent` 与 `ResponsiveTwoColumn` 在平板横屏下可良好分栏，但 `RoleSelect` 等页面外未提供侧边栏（`NavigationRail`）以充分利用平板宽屏。
8. **排版与动效**：[Type.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/Type.kt#L23) 中 `headlineSmall`（`22.sp`）大于 `headlineMedium`（`20.sp`），存在字号阶梯倒挂；[RoleSelectScreen.kt:38-47](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/role/RoleSelectScreen.kt#L38-L47) 的无限循环动画未遵循系统“减弱动态效果”开关。
9. **Emoji 使用与文案语气**：应用面向家长与儿童，文案语气温暖鼓励（如 `TutoringCopy`、`ChildHomeStrings`），双语对齐度高。但全工程过度依赖系统 Emoji 作为核心图标与宠物/成就主体，跨平台与不同 Android ROM 渲染风格不统一。

---

## 6. 无障碍与信任/隐私

1. **无障碍语义（Accessibility）覆盖不足**：全 `ui/` 目录仅检测到 65 处 `contentDescription`/`semantics`/`testTag`，其中 **25 处为 `contentDescription = null`**。自绘图表（`Canvas`）、`RoleCard` 渐变卡片、积分进度条及纯 Emoji 装饰按钮缺乏 TalkBack / VoiceOver 朗读标签与合并语义（`mergeDescendants`）。
2. **触控尺寸与字体缩放**：[CommonComponents.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/common/CommonComponents.kt) 中的 `IconButton` 符合 48dp 最小触控要求，但部分卡片内紧凑 `TextButton`、小圆点打卡钮或筛选标签在未显式设置 `minimumInteractiveComponentSize` 时易偏小；全工程文本使用 `sp`，支持系统字体缩放，但部分固定高度容器（如 `IntrinsicSize.Min` 或窄行 `Row`）在 1.5x+ 大字体下存在文字截断风险。
3. **对比度**：[Color.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/Color.kt#L11-L40) 的主色、错误色与反色容器对比度均经过 WCAG AA（≥4.5:1）计算校准，表现优秀。
4. **隐私与数据安全边界**：
   - **已落地高标准保护**：Analytics 仅上报抽象枚举与路由首段（[App.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/App.kt#L87)），绝不上报儿童姓名/错题文本/任务标题；关闭开关直接拦截在 SDK 调用之前（[AnalyticsReporter.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/platform/AnalyticsReporter.kt#L37-L39)）。
   - **待补齐信任披露**：本地数据存储、拍照权限用途、手动文件分享及分析采集缺乏页面级“隐私说明摘要”入口（尤其针对儿童学习类应用商店合规审核）。

---

## 7. Top 15 改进项（按影响/成本排序）

| 排名 | 改进项 | 优先级 | 影响面 | 预估工作量 | 核心文件 |
|---|---|---|---|---|---|
| 1 | 持久化 `AppNavigator` 导航栈（`rememberSaveable`）与恢复相机/选文件状态 | P0 | 消除系统杀进程丢栈与丢照片/文件 | 1.5 人天 | [AppNavigator.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/navigation/AppNavigator.kt#L45), [CameraCaptureActivity.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/CameraCaptureActivity.kt) |
| 2 | 移除 `USE_EXACT_ALARM` 并增加通知/闹钟权限状态条与系统设置引导 | P0 | 消除 Google Play 拒审风险与无声失效 | 1 人天 | [AndroidManifest.xml](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/AndroidManifest.xml#L17), [MainActivity.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/MainActivity.kt) |
| 3 | 修复 `WeeklyReportReceiver` 在 `firstDayOfWeek == SUNDAY` 时 `weekStart` 指向下周 Bug | P1 | 修复英文/周日首日环境下周报恒报 0 的 Bug | 0.5 人天 | [WeeklyReportReceiver.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/androidMain/kotlin/com/hstudy/app/platform/WeeklyReportReceiver.kt#L33-L37) |
| 4 | 在 `ParentSettingsScreen` 接入 `BackupHelper.shareBackup`/`importBackup` + iOS 恢复后防误操作遮罩 | P1 | 打通换机/重装整库迁移闭环 | 1 人天 | [ParentSettingsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt#L155-L228), [BackupHelper.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/BackupHelper.kt#L132-L152) |
| 5 | 补齐 3 个流水/商店列表 `LazyColumn` 的稳定 `key` | P1 | 消除列表增删滚动闪烁与状态错乱 | 0.5 人天 | [ChildPointsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildPointsScreen.kt#L168), [ChildRewardStoreScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildRewardStoreScreen.kt#L133), [ParentPointsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentPointsScreen.kt#L209) |
| 6 | 全量迁移 `collectAsState` → `collectAsStateWithLifecycle`，并在 `ChildHomeScreen` 接入 `rememberAppDate()` 与 `remember` Flow | P1 | 消除后台无效重组与跨午夜不刷新问题 | 1.5 人天 | [ChildHomeScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildHomeScreen.kt#L76-L104) |
| 7 | 接入 Firebase Crashlytics（含非致命错误上报，受用户隐私开关控制） | P1 | 补齐线上崩溃与迁移异常可观测性 | 1.5 人天 | [composeApp/build.gradle.kts](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/build.gradle.kts), [MigrationSafetyHelper.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/local/MigrationSafetyHelper.kt) |
| 8 | 开启 Release R8 混淆压缩（`isMinifyEnabled = true`）并补齐 ProGuard keep 规则 | P1 | 缩小安装包体积、保护代码与优化启动 | 1.5 人天 | [composeApp/build.gradle.kts](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/build.gradle.kts#L125) |
| 9 | 为孩子端/家长端引入底部 `NavigationBar`（平板 `NavigationRail`），重构 `ChildHomeScreen` 信息密度 | P1 | 大幅降低 43 个页面的导航跳转深度与首屏拥挤 | 3 人天 | [AppNavGraph.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/navigation/AppNavGraph.kt), [ChildHomeScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildHomeScreen.kt) |
| 10 | 番茄钟启动自动注册一次性系统到期本地提醒（取消/完成时同步撤回） | P1 | 确保锁屏/后台专注结束时孩子能收到响铃提醒 | 1 人天 | [PomodoroTimer.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/common/PomodoroTimer.kt) |
| 11 | `MigrationSafetyHelper.backupIfExists()` 同步处理 `-wal`/`-shm`（或 checkpoint） | P2 | 确保迁移前安全网备份不丢失未 checkpoint 数据 | 0.5 人天 | [MigrationSafetyHelper.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/local/MigrationSafetyHelper.kt#L73) |
| 12 | 表单页面补齐 `ImeAction.Next/Done`、`imePadding()` 与错题快速拍照录入 | P2 | 消除软键盘遮挡并降低低龄儿童录入阻力 | 1 人天 | [ChildMistakeAddScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/mistake/ChildMistakeAddScreen.kt) |
| 13 | 移除 `ParentSettingsScreen` 过时 `partialTranslationNote`，补充版本号与隐私说明入口 | P2 | 消除英文态误导提示并完善合规披露 | 0.5 人天 | [ParentSettingsScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt#L387) |
| 14 | 补齐核心交互控件（卡片按钮、自绘图表、纯图标/Emoji 操作）无障碍 `semantics` 与修复 `Type.kt` 字号倒挂 | P2 | 提升 TalkBack/VoiceOver 与大字体缩放体验 | 1.5 人天 | [Type.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/Type.kt#L23), [ParentDashboardScreen.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentDashboardScreen.kt#L235) |
| 15 | 补充 Compose UI 自动化核心路径测试与 iOS 真机签名归档 CI 流水线 | P2 | 补齐 UI 回归与 iOS 商业分发自动化证据链 | 2.5 人天 | [.github/workflows/release.yml](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/.github/workflows/release.yml#L82-L111) |

---

## 8. 分阶段路线图

- **Phase 1：稳定性、合规与快速止血（约 1 周，覆盖 Top 1~6）**
  - 修复进程重建丢栈/丢照片、移除 `USE_EXACT_ALARM` 并补齐通知权限引导、修复周报 `weekStart` 周日 Bug、补齐设置页整库备份分享/导入 UI、补齐列表 `key`、迁移 `collectAsStateWithLifecycle` 与首页 `rememberAppDate()`。
- **Phase 2：可观测性、性能与发布加固（约 1 周，覆盖 Top 7、8、10、11、13）**
  - 接入 Crashlytics 非致命异常上报、开启 R8 混淆并完成全链路回归、番茄钟绑定一次性到期提醒、完善 `-wal` 迁移备份与设置页信息披露。
- **Phase 3：信息架构重塑与交付自动化（约 2 周，覆盖 Top 9、12、14、15）**
  - 上线 `NavigationBar`/`NavigationRail` 主导航收敛首页密度、优化长表单键盘与错题快速拍照、补齐无障碍语义与新手 3 步引导、落地 Compose UI 测试与 iOS 真机签名归档流水线。

---

## 9. 需要动态验证的清单

1. **iOS 真机通知全链路**：`IOSNotificationDelegate` 在前台展示横幅、锁屏推送、冷启动点击通知跳转目标路由（`handleIosNotificationRoute`）、`IosNotificationScheduler.rescheduleAll` 多星期几重复触发与 `cancelKind` 清理准确性。
2. **Android 进程重建恢复**：开启开发者选项“不保留活动”或 `adb shell am kill` 后验证导航栈、拍照回传、文件选择器回传的完整性。
3. **Android 14+ 精确闹钟降级与 Doze 触达**：关闭系统“闹钟和提醒”特殊权限后，验证 `ScheduleAlarmReceiver` 降级 `setAndAllowWhileIdle` 的实际延迟与重注册稳定性。
4. **R8 混淆下的序列化与 Room 反射**：开启 `isMinifyEnabled = true` 后回归 `BackupHelper`、`FamilySyncHelper`（`kotlinx.serialization`）、Room 实体/DAO 及 Firebase Analytics。
5. **跨午夜停留与大字体极限布局**：应用常驻跨越 00:00 验证首页/计划/日程自动刷新；系统字体调至 1.5x~2.0x 下核查卡片与按钮是否发生文字截断或溢出。

---

## 10. 已做得好的保护措施

1. **双端真事务原子性与不变量防线**：Android（`withTransaction`）与 iOS（`useWriterConnection { immediateTransaction }`）均具备真事务保护，配合 `PointRepositoryInvariantTest`、`HabitMistakeRewardAtomicityTest`、`SpendPointsConcurrencyTest` 等全面守护账本守恒。
2. **生产级备份校验与崩溃回滚机制**：[BackupHelper.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/BackupHelper.kt) 结合 `SqliteBackupValidator` 与 `DatabaseRestoreRecovery`（`PREPARED`/`COMMITTED` 日志 + `.bak` 回滚），即使在恢复中途杀进程也能在下次启动前无损恢复原库。
3. **物理数据库迁移验证链**：[AppDatabase.kt](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/composeApp/src/commonMain/kotlin/com/hstudy/app/data/local/AppDatabase.kt#L36) 开启 `exportSchema = true`，配合 `12/13/14.json` 与 `PhysicalMigrationChainTest`、`MigrationV13To14Test`，确保版本升级结构与数据安全。
4. **严格的双语与隐私边界 CI 静态闸门**：[.github/workflows/android.yml](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/.github/workflows/android.yml#L38-L58) 通过 4 道 i18n 边界/等价闸门、`analytics_call_sites.py`、`no_duplicate_approval_api.py` 与 `check_release_version.py` 形成强力工程护栏。
5. **Android 密钥轮换签名链与 iOS 模拟器存活门禁**：[release.yml](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/.github/workflows/release.yml#L42-L71) 通过 `apksigner rotate` 兼顾 Android 8.x 旧签名升级与 9+ 新签名；[ios.yml](file:///d:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/.github/workflows/ios.yml#L47-L120) 通过 95 秒模拟器存活观测与 Plist 断言兜底拦截启动期崩溃。

---

## 11. Robo / Material 3 / Firebase 免费能力增补（2026-11-29）

本节基于 Firebase Test Lab `matrix-vjl03zzy68r1a` 的真实制品，详细证据见 [Robo/M3/Firebase 增补报告](antigravity-v333-robo-m3-firebase-review-2026-11-29.md) 与 [证据目录](../.verify-robo-vjl03zzy68r1a/)。

### 11.1 Robo 结果

- 结果：成功，5 分 10 秒。
- 动作：105（84 TAP、17 SWIPE、3 TYPE_TEXT、1 LAUNCH），全部 `SUCCESS`。
- 探索集中度：40/105 个动作为同屏操作；目的屏 16（舒尔特方格）被命中 14 次、屏 14（番茄钟）7 次，说明 Robo 在密集可点击区域“打转”，不能替代业务闭环断言。
- 屏幕：41；Activity：3。
- 主要覆盖：角色选择、家长控制台、任务布置/管理/编辑、孩子首页、今日打卡、番茄钟、舒尔特方格、宠物/成长路径。
- 未覆盖：错题、相机/证明、备份恢复、家庭同步、设置、通知权限、精确闹钟、进程重建、奖励兑换、心愿、幸运抽奖、周报统计。

**判断**：Robo 证明基础页面可探索，但没有业务断言，不能替代 instrumentation。下一阶段应把关键路径脚本化，并对打卡、审批、备份恢复、拍照等增加数据库/文件级断言。

### 11.2 自动无障碍结果

Firebase 控制台报告 **28 个问题**：6 个错误、18 个公告、4 个提示。

- 触摸目标：3 个错误，代表样本高度仅 13dp，低于 48dp 建议。
- 低对比度：14 个公告，代表样本对比度 2.03:1（`#CF9B34` on `#ECE6E3`）。
- 内容标签：11 个（3 错误、4 公告、4 提示）。
- 实施：0 个问题。

**判断**：M3 视觉基础较好，但无障碍是当前最明确的实现短板，应列为 P1。

### 11.3 Material 3 与 UE

- **符合项**：语义色、卡片层级、Chip、Top App Bar、空状态、番茄钟单一主操作整体符合 M3。
- **主要缺口**：43 个路由缺少 `NavigationBar` / `NavigationRail`；孩子首页信息密度过高；任务编辑表单偏长；`headlineSmall` 字阶倒挂；Canvas 图表缺少语义摘要；无限动效未覆盖减弱动效偏好。
- **建议**：先修无障碍，再引入持久主导航和“今日主线”首页，最后处理表单分层、图表语义和动效偏好。

### 11.4 Firebase 免费能力

官方定价确认 Crashlytics（移动端）、Performance Monitoring、Remote Config、In-App Messaging、FCM、App Distribution、App Check 均为免费或含免费额度。推荐顺序：

1. **Crashlytics**：崩溃/ANR/非致命异常与 mapping 符号化。
2. **Performance Monitoring**：启动、屏幕渲染、列表与备份恢复自定义 trace。
3. **App Distribution**：统一 APK/IPA 测试分发与反馈。
4. **Remote Config**：kill switch、渐进发布、新手引导变体。
5. **In-App Messaging / FCM**：在隐私与家长控制边界明确后，做 contextual reminder 和跨设备通知。

**Test Lab 风险**：官方已确认 Firebase Test Lab 将于 **2027-09-30** 关停；当前 Spark 配额为每日 10 次虚拟设备 / 5 次实体设备测试。继任者 Developer Device Platform 需要启用结算，费率匹配促销至 **2027-04-30**。应沉淀 Robo script / instrumentation 资产，并尽早评估迁移成本与设备覆盖。

### 11.5 修订后的下一阶段 Top 10

1. 修复 Firebase 无障碍错误（触控、对比度、内容标签）。
2. 引入 NavigationBar / NavigationRail。
3. 收敛孩子首页为“今日主线 + 单一主 CTA”。
4. 为关键业务补 Robo script / instrumentation 断言。
5. 接入 Crashlytics 与 Release mapping 上传。
6. 接入 Performance Monitoring 与自定义 trace。
7. 修复字阶倒挂、图表语义和动效偏好。
8. 任务编辑表单分层与快速模板。
9. 增加深色、大字体、减弱动效测试矩阵。
10. 使用 App Distribution 并规划 Test Lab 迁移。

### 11.6 独立复核与动态验证

- **独立复核来源**：Antigravity 返回额度耗尽后，按用户指示由本地 Cursor（Grok 4.6 Medium）对同一批 Robo 证据与 v3.3.3 源码生成独立报告；Qoder 逐项核验后仅合并可证实结论。详见 [独立复核报告](antigravity-v333-robo-m3-firebase-review-2026-11-29.md)。
- **新增量化证据**：`Screen.kt` 实际包含 **43 个路由**；Robo 105 个动作中 **40 个为同屏操作**，目的屏 16 被命中 14 次、屏 14 被命中 7 次，支持“探索预算耗在密集区域”的判断。
- **周报 Bug 已动态复现**：使用 Android Studio JBR 运行与 `WeeklyReportReceiver` 相同的 `Calendar` 运算，Locale.US 下 `2026-11-29 20:00` 被推移到 `2026-11-30 00:00`，周日记录被排除。复现源码与输出见 [WeeklyReportCalendarRepro.java](../.verify-robo-vjl03zzy68r1a/WeeklyReportCalendarRepro.java) 和 [复现日志](../.verify-robo-vjl03zzy68r1a/weekly-report-calendar-repro.txt)。
- **无障碍结论收紧**：28 项扫描计数与 2.0253:1 对比度已确认；但 `PomodoroTimer` 等带可见文本的按钮使用 `contentDescription=null` 属于避免重复朗读，不能直接映射到 11 个 Content label 问题，具体控件仍需 Accessibility Scanner / TalkBack 定位。
- **Firebase 迁移边界**：官方确认 Test Lab 2027-09-30 关停，Spark 每日 10 次虚拟 / 5 次实体测试；DDP 需要结算且费率匹配促销至 2027-04-30，迁移评估应同时考虑成本与设备覆盖。

