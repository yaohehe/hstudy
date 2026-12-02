# HStudy v3.3.3 独立审查：Robo 路径、Material 3 / UX、无障碍与 Firebase 免费能力

> **审查日期**：2026-11-29  
> **审查角色**：独立复核（基于 Firebase Test Lab 原始制品 + worktree 源码对照；不复述既有二次报告结论）  
> **执行工具**：本地 Cursor（Grok 4.6 Medium，用户授权接替额度耗尽的 Antigravity）；本文件由 Cursor 生成，Qoder 逐项核验并修订  
> **产品基准**：`origin/main` `305d49c969cc811dc7be35167647fcd0f544df70`（tag `v3.3.3` / Merge PR #8）  
> **源码读取根**：`D:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening`（worktree `HEAD`=`878b805`，是 `305d49c` merge 的 feature 父提交；Qoder 已用 `git diff --quiet` 确认两者代码树完全一致）  
> **动态证据根**：`D:/game/hstudy-1/.verify-robo-vjl03zzy68r1a`（矩阵 `matrix-vjl03zzy68r1a`）  
> **方法约束**：按页面组分阅 `contact-1/2/3.jpg`，**未**逐张加载 `screenshots/0–40.png` 全量大图；未改产品代码/测试/构建/其他文档；未 commit / push。  
> **状态口径**：**已确认**＝制品或源码可直接复现；**待验证**＝需真机/额外矩阵/TalkBack 实跑才能落锤。

---

## 1. 执行摘要

Firebase Test Lab Robo（Pixel 5 / API 30 / en-US / 竖屏）**状态成功**，总时长约 **5 分 10 秒**，抓取约 **4 分 57 秒**；控制台统计 **105 操作 / 3 Activity / 41 屏幕**（证据：`firebase-robo-graph.png`）。`actions.json` 解析结果与之一致：`SUCCESS` 105/105，动作构成为 **LAUNCH 1 + TAP 84 + SWIPE 17 + TYPE_TEXT 3**；屏幕 ID `0–40` 全覆盖。控制台同时显示项目处于 **Spark（免费）**，并有 **Test Lab 将于 2027-09-30 关停** 的官方弃用横幅。

按联系表页面组观察，本轮有效探索集中在：角色选择 → 家长控制台/证明空态/布置任务 → 孩子首页 → 番茄钟与舒尔特 → 宠物/成长路径 → 今日打卡与待审态 → 回到家长控制台 → 任务管理与编辑表单。**同一屏内反复操作占比高**（同屏动作约 40/105；屏幕 16 目的命中 14 次最高），说明 Robo 在可点击密集区“打转”，而非沿业务闭环推进。

**五项结论（优先级从高到低）**：

1. **Robo 成功 ≠ 业务验证完成（已确认）**：无家长密码门、无证明拍照、无审批入账、无备份导入 UI 路径、无设置/错题/奖励兑换等关键闭环；`crawlscript.json` 为 `strict=true` 的复现脚本，不含断言。  
2. **自动无障碍 28 项需当作质量债（已确认计数，待定位到控件）**：Errors 6 / Announcements 18 / Info 4；含 13dp 触控与 2.03:1 对比度样本（`firebase-a11y.txt`）。  
3. **M3 视觉组件基础可用，信息架构不足（已确认）**：Card / Chip / FAB / Snackbar / 空态齐备；但 `Screen.kt` 共 **43** 个路由，工程内 **0** 处 `NavigationBar`/`NavigationRail`，仍为 Hub-and-Spoke。  
4. **Firebase 免费能力远未用满（已确认）**：当前仅接入 Analytics；Crashlytics / Performance / App Distribution / Remote Config / FCM / In-App Messaging 等 Spark 无成本产品未进依赖。  
5. **与上架/稳定性相关的源码风险仍在（已确认，非本轮 Robo 覆盖）**：`USE_EXACT_ALARM`、进程重建丢导航/相机回调、周报 `weekStart` 计算、备份 API 无 UI 入口等。

---

## 2. 证据矩阵

| ID | 证据 | 用途 | 本报告用法 |
|---|---|---|---|
| E1 | `contact-1.jpg`（0–13） | 角色/家长/证明空态/布置任务/孩子首页/番茄钟 | 页面组 A–D 视觉与流程 |
| E2 | `contact-2.jpg`（14–27） | 番茄规则/舒尔特/宠物/打卡/待审 | 页面组 D–F |
| E3 | `contact-3.jpg`（28–40） | 宠物/家长回访/任务管理/编辑表单 | 页面组 F–H |
| E4 | `actions.json` | 105 事件、屏间转移、动作类型 | 量化覆盖与“打转” |
| E5 | `crawlscript.json` | `strict` / `shouldWaitForElement` / VIEW_CLICKED|SWIPED | 脚本可复现性；无断言 |
| E6 | `firebase-robo-graph.png` | 成功、时长、105/3/41、Spark、弃用横幅 | 控制台权威数字 |
| E7 | `firebase-a11y.txt` + `firebase-a11y-overview.png` | 28 项分类与样本 | 无障碍专节 |
| E8 | worktree `Screen.kt` / `Type.kt` / `Color.kt` / `AppNavigator.kt` / Manifest / 主题与 UI | 路由、字阶、权限、导航、标签 | 源码对照 |
| E9 | [Firebase Pricing](https://firebase.google.com/pricing)、[pricing plans](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans)、[Remote Config pricing](https://firebase.google.com/docs/remote-config/pricing)、[Test Lab migrate FAQ](https://firebase.google.com/docs/test-lab/migrate-faq)（访问日期 2026-11-29） | Spark 能力与 Test Lab 弃用 | Firebase 专节 |

**限制（已确认）**：联系表可判断页面与大致状态，**不能**精确量测触控 dp、字体缩放、深色对比；`firebase-a11y.txt` 内容标签细节在浏览器对话框打断后未完整落盘；本轮未重新跑 Gradle / 真机 TalkBack / iOS。

---

## 3. Robo 路径与覆盖缺口

### 3.1 联系表页面组（不加载 41 张大图）

| 组 | 截图 | 观察（联系表） | 覆盖判定 |
|---|---|---|---|
| A 环境/入口 | 0–1 | Pixel 5 / API 30 元数据；“Who are you?” 家长/学习者双卡 | 入口已触达 |
| B 家长工作台 | 2–4 | 日览指标、Quick setup、学习追踪与高级设置菜单 | 菜单可见；多数入口未点入 |
| C 证明空态 | 5–6 | Proof review Pending(0) / All，“No proofs to review” | **空态已确认**；有数据审批 **未覆盖** |
| D 布置今日任务 | 7–9 | 模板 Chip、中文标题输入、Snackbar“Task assigned…” | 表单+反馈已确认；持久化 **待验证** |
| E 孩子首页/专注 | 10–14 | Lv.1、打卡入口、番茄时长 Chip、目标下拉、Points rules | 首屏与番茄配置已覆盖 |
| F 训练/宠物 | 15–20, 27–28 | 舒尔特介绍+5×5；宠物蛋、Feed/Play、积分不足提示、成长路径 | 激励链路表层已覆盖；兑换商店深层 **未覆盖** |
| G 今日打卡 | 21–26 | All/Basic/Advanced/Habits；打卡→Pending approval；Snackbar +7 | 打卡 UI 态已确认；家长审批入账 **未覆盖** |
| H 任务管理/编辑 | 29–40 | 家长回访；任务列表+编辑/删除；Edit task 模板云+分类/频次；FAB | 编辑器停留过久；保存业务结果 **待验证** |

### 3.2 动作与图结构（已确认，E4/E6）

- **Activities=3** 与 Manifest 一致：`MainActivity`、`FilePickerActivity`、`CameraCaptureActivity`（`AndroidManifest.xml`）。Robo **未**稳定进入后两者（无相机/文件选择器业务屏）。  
- **高命中目的屏**：16（舒尔特游玩，14 次）、14（番茄，7）、21/40/10/11/26 等——训练格与编辑器消耗了探索预算。  
- **TYPE_TEXT×3**：屏 6（布置任务）、35→36、34→39（编辑任务字段，含中文标签）。证明能输入，不证明校验/落库。  
- **脚本**：`crawlscript.json` `executionMode.strict=true`、`shouldWaitForElement=true`，动作以 `VIEW_CLICKED` / `VIEW_SWIPED` 为主，适合回归复现，**不是**契约测试。

### 3.3 覆盖缺口清单（对照 `Screen.kt` 43 路由）

| 缺口 | 状态 | 依据 |
|---|---|---|
| 家长密码门（错误/正确/重建后仍保护） | 未覆盖 | 联系表未见密码 UI；路径直入 ParentHome |
| `ParentApproval` 真实入账/撤回 | 未覆盖 | 仅孩子侧 Pending；无家长审批屏 |
| `ChildProofCapture` / 相机权限 / 进程重建 | 未覆盖 | 无拍照预览；`CameraCaptureActivity` 静态 callback（源码） |
| 错题增删改查 / 拍照 | 未覆盖 | 菜单可见未进入 |
| 奖励店兑换 / 幸运抽奖 / 心愿 / 日程 | 未覆盖 | setup 提示“No wish/schedule”但未完成设置流 |
| `ParentSettings`、通知权限引导 | 未覆盖 | MainActivity 拒绝时静默降级 |
| 整库 `shareBackup`/`importBackup` UI | 未覆盖+源码缺口 | API 仅在 `BackupHelper.kt`+测试；UI 无调用点 |
| 深色 / 大字体 / 横屏 / API 33+ | 未覆盖 | 单矩阵浅色默认 |
| 业务断言（余额、幂等、闹钟取消） | 缺失 | 105×SUCCESS 仅交互成功 |

### 3.4 建议补强的脚本优先级

| 优先级 | 脚本主题 | 最小断言 |
|---|---|---|
| P0 | 密码门 | 错拒/对过；kill 进程后仍拦截 |
| P0 | 打卡→审批→余额 | 待审+1；批准后余额只加一次；撤回对称 |
| P0 | 证明拍照 | 拒权/取消/成功；“不保留活动”后路径不丢 |
| P0 | 备份导入 | 坏文件拒绝；好文件行数一致；失败可回滚 |
| P1 | 错题复习 / 精确闹钟 / 家庭同步 | 状态机与权限降级 |
| P2 | 深色+字体缩放+TalkBack | 与无障碍 CI 合流 |

---

## 4. Material 3 与 UX 完整性

### 4.1 已确认符合项（联系表 + 源码）

- **色板与容器**：暖橙主色 + 绿次色 + 表面层级；`Color.kt` 注释显示曾针对对比度做过 token 调整（如 Primary `0xFFA65100`、Error `0xFFC62828`）。  
- **组件形态**：Top App Bar、Elevated/Filled Card、Filter/Suggestion Chip、FAB（任务管理）、Snackbar、空态插画文案在 C/G 组清晰。  
- **专注场景**：番茄大字号倒计时 + 单一主操作，符合儿童“一眼看懂”。  
- **双语**：en-US 壳 + 任务中文内容混排，联系表未见明显英文截断（**长文案/大字体仍待验证**）。

### 4.2 主要问题

| # | 问题 | 优先级 | 证据 | 状态 |
|---|---|---|---|---|
| M1 | 无持久主导航，43 路由靠首页卡片+返回栈 | P1 | `Screen.kt` 43 `data object`；全工程无 `NavigationBar`/`NavigationRail`；截图 2–4 / 10 / 29–31 | 已确认 |
| M2 | 孩子首页信息过载，主 CTA 不突出 | P1 | contact 10/17/26/27；`ChildHomeScreen` 多模块堆叠 | 已确认（视觉）；重组性能 **待验证** |
| M3 | 任务编辑表单过长，Robo 在 34–40 滞留 | P1 | contact-3；目的屏 40 命中 6 次 | 已确认 UX 负担；保存正确性 **待验证** |
| M4 | `headlineSmall(22sp) > headlineMedium(20sp)` 字阶倒挂 | P2 | `Type.kt:22–23` | 已确认 |
| M5 | Dashboard `Canvas` 折线无线读屏摘要 | P2 | `ParentDashboardScreen.kt:235` 起 Canvas 无 `semantics` | 已确认 |
| M6 | 角色页无限循环动画未接减弱动态效果 | P2 | `RoleSelectScreen` `animateFloat`；无 `LocalReduceMotion` 引用 | 已确认缺口；系统偏好行为 **待验证** |
| M7 | 宠物/成就依赖 Emoji，跨端外观不一 | P2 | contact 17–20 / 28 | 视觉已确认；需矢量替换方案 **待定** |
| M8 | 深色主题 token 存在但本轮无截图 | P2 | `Color.kt` Dark*；矩阵仅浅色 | 待验证 |

### 4.3 UX 完整性短评

家长侧“工作台卡片网格”对配置期友好，但对日频审批/布置效率一般；孩子侧打卡→待审→宠物反馈闭环在 G/F 组已能看懂，但**审批闭环断裂**使激励系统在真实家庭场景仍半完成。Quick setup 明确指出 wish/schedule 未设，却未引导 Robo（或用户）完成——属于**可发现性有、完成率未证**。

---

## 5. 无障碍：28 项发现

### 5.1 控制台汇总（已确认，E7）

| 维度 | 数量 |
|---|---|
| 总计 | **28** |
| Errors | **6** |
| Announcements | **18** |
| Info | **4** |
| Touch target size | **3 errors** |
| Low contrast | **14 announcements** |
| Content labels | **11**（3 errors + 4 announcements + 4 info） |
| Implementation | **0** |

设备上下文与 Robo 相同：Pixel 5 / API 30 / en-US / portrait。

### 5.2 代表性样本与源码对照

| 样本 | 扫描结论 | 源码/视觉对照 | 状态 |
|---|---|---|---|
| 触控高度 **13dp**（建议 ≥48dp） | Error | Compose 路径 `ComposeView...View[6]`；疑似过密可点装饰/自定义点击区，**非** `ParentTaskManage` 的标准 `IconButton`（该处已有 contentDescription） | 计数已确认；**具体 composable 待验证**（需 a11y 详情或本地 Accessibility Scanner） |
| 文本 `#CF9B34` on `#ECE6E3`，对比度 **2.03:1** | Announcement | 主题 SurfaceContainerHigh≈`#EDE6E3`；`#CF9B34` **不在** `Color.kt` 命名 token——更像运行时混合色/未入主题的强调色/图表或徽章 | 扫描已确认；**色值来源待验证** |
| Content labels ×11 | 混合严重度 | `ui/` 下确有 `contentDescription = null`；但 `PomodoroTimer` 的 Play/Pause/Stop 图标旁均有可见文本标签，`null` 在此用于避免重复朗读，**不能**据此认定其对应扫描问题 | 模式存在；与 11 项的一一映射 **待验证** |

### 5.3 解读

- M3 视觉“好看”不能抵消 **6 个 Error**：儿童 + 家长双用户都可能依赖较大触控与 TalkBack。  
- 14 条低对比度以 Announcement 上报，但 2.03:1 对小文本远低于 WCAG 4.5:1，应升为发布阻断候选。  
- 图表 Canvas、Emoji 宠物、纯图标按钮是标签债高发区；Robo 自动扫描**未**替代人工 TalkBack 走查。

---

## 6. Firebase 免费能力（官方文档，2026-11）

### 6.1 当前工程占用（已确认）

- 依赖：`firebase-analytics`（`libs.versions.toml` / `composeApp/build.gradle.kts`）+ `AndroidFirebaseAnalytics`。  
- **未发现** Crashlytics、Performance Monitoring、Remote Config、FCM、In-App Messaging、App Distribution、App Check 的 Gradle 依赖。  
- Release：`isMinifyEnabled = false`（无 R8 mapping 上传链）。  
- 控制台：Spark 计划（`firebase-robo-graph.png`）。

### 6.2 Spark / 无成本能力对照（官方）

| 产品 | 官方免费口径 | 对 HStudy 的价值 | 建议 | 状态 |
|---|---|---|---|---|
| Analytics | No-cost | 已用；事件需继续避免儿童 PII | 保持并审计事件字典 | 已接入 |
| Crashlytics（移动） | No-cost | 崩溃/ANR/迁移失败可见 | **立即** | 未接入（已确认） |
| Performance Monitoring | No-cost | 启动、列表、备份 trace | Crashlytics 后 | 未接入 |
| App Distribution | No-cost | 测试包分发与反馈 | P1 | 未接入 |
| Remote Config | Spark 至多 **100k fetch/日/项目**（2026-09-01 起计价结构；超限 Spark 有宽限后节流） | kill switch、渐进开关 | P1/P2 | 未接入 |
| Cloud Messaging | No-cost | 跨设备审批提醒（需隐私设计） | P2 | 未接入 |
| In-App Messaging | No-cost | 权限/功能发现（须可关闭） | P2 | 未接入 |
| App Check | No-cost（provider 配额） | 未来后端/同步防护 | 按后端规划 | 未接入 |
| A/B Testing | No-cost | onboarding 文案实验 | P3 | 未用 |
| Test Lab | Spark：虚拟 10 + 物理 5 次/日 | 本轮 Robo 来源 | **资产化并迁移** | 使用中但 **2027-09-30 关停**（官方 FAQ） |

**迁移要点（已确认，官方）**：继任者为 Google Cloud **Developer Device Platform**；关停后 Firebase Test Lab 控制台/API 不可用；DDP **需要 billing**；价格匹配促销至 2027-04-30。

### 6.3 推荐接入顺序

1. Crashlytics + 将来开启 minify 时的 mapping/dSYM  
2. Performance 自定义 trace（冷启动、ChildHome、任务列表、restore）  
3. App Distribution 纳入发布流水线  
4. Remote Config kill switch（高风险开关）  
5. 隐私边界清晰后再评 FCM / In-App Messaging  

---

## 7. 其他源码风险（Robo 未覆盖但影响发布）

| 风险 | 证据 | 状态 |
|---|---|---|
| 同时声明 `USE_EXACT_ALARM` + `SCHEDULE_EXACT_ALARM` | `AndroidManifest.xml:17–18` | 已确认；Play 政策影响 **待法务/上架验证** |
| 导航 `remember` 非 `rememberSaveable`，重建丢栈 | `AppNavigator.kt:45` | 已确认 |
| 相机/选文件静态 `callback`，重建直接 finish | `CameraCaptureActivity` companion callback | 已确认 |
| 周报 `weekStart` 未固定 `firstDayOfWeek=MONDAY` | `WeeklyReportReceiver.kt:33–37`；`weekly-report-calendar-repro.txt` | **已动态复现**：Locale.US 的 2026-11-29 20:00 经相同 Calendar 运算后变为 2026-11-30 00:00，周日记录被排除 |
| 通知拒绝静默 | `MainActivity.kt` 回调空实现 | 已确认 |
| 备份 API 无设置页入口 | 仅 `BackupHelper` + androidTest | 已确认 |
| UI 普遍 `collectAsState`，无 `collectAsStateWithLifecycle` | 多屏 count；ChildHome 约 15 处 | 已确认模式；卡顿 **待验证** |

---

## 8. Top 15 优先级

| 排名 | 项 | 优先级 | 主要证据 | 状态 |
|---|---|---|---|---|
| 1 | 定位并修复 a11y 6 Errors（含 13dp 触控）与 2.03:1 对比度 | P0/P1 | E7；具体控件与色值来源待定位 | 问题已确认；补丁 **待做** |
| 2 | 补 P0 Robo/instrumentation：审批入账、密码门、拍照重建、备份 | P0 | E4 无断言；源码相机/备份缺口 | 缺口已确认 |
| 3 | 引入 NavigationBar（手机）/ NavigationRail（宽屏）收敛 43 路由 | P1 | `Screen.kt`；截图 2–4/10/29 | 已确认 |
| 4 | 孩子首页改为“今日主线 + 单一主 CTA” | P1 | contact 10/17/26 | 已确认 |
| 5 | 接入 Crashlytics | P1 | 官方免费；依赖缺失 | 已确认 |
| 6 | 为 Icon/Canvas/Emoji 补齐可读 `contentDescription`/`semantics` | P1 | null 标签清单；Canvas:235 | 已确认 |
| 7 | 任务编辑默认字段折叠 + 模板一键 | P1/P2 | contact 34–40 | UX 已确认 |
| 8 | Performance Monitoring + 关键 trace | P1 | 官方免费 | 未接入 |
| 9 | 设置页暴露备份导出/导入 | P0/P1 | `BackupHelper` 无 UI | 已确认 |
| 10 | 修复字阶倒挂 `headlineSmall/Medium` | P2 | `Type.kt:22–23` | 已确认 |
| 11 | 去掉或降级 `USE_EXACT_ALARM`，补权限引导 | P1 | Manifest；MainActivity | 已确认；商店结果 **待验证** |
| 12 | 导航与相机结果持久化（Saveable / 非静态 callback） | P0 | AppNavigator；CameraCapture | 已确认 |
| 13 | App Distribution + 深色/字体 Robo 矩阵 | P1 | 官方；本轮单配置 | 部分待验证 |
| 14 | Remote Config kill switch；规划 Test Lab→DDP | P2 | 官方定价/弃用 FAQ | 文档已确认 |
| 15 | 无障碍 CI 闸门 + 截图黄金基线 | P1 | E1–E7 | 流程 **待建** |

---

## 9. 分阶段路线图

### Phase A（约 1 周）— 阻断项与可观测性

- 修 6 个 a11y Error + 最高危对比度；补齐关键按钮标签。  
- 落地 Crashlytics；修相机/导航进程重建；设置页挂上备份。  
- 编写并跑通 P0 四条业务脚本（密码、审批、拍照、备份）。

### Phase B（约 1–2 周）— 信息架构与表单

- NavigationBar/Rail；孩子首页主线化；任务编辑分层。  
- 修正 Type 字阶；Dashboard 图表语义；减弱动效。  
- 处理 `USE_EXACT_ALARM` 与通知拒权引导。

### Phase C（约 1 周）— 发布与迁移

- Performance + App Distribution；Remote Config 开关。  
- 扩展 Test Lab 矩阵（深色/字体/API 33）；导出脚本资产；调研 DDP 计费与设备目录。  
- 评估 FCM 审批提醒（隐私评审通过后）。

---

## 10. 动态验证清单

| # | 验证项 | 为何需要动态 | 建议环境 |
|---|---|---|---|
| V1 | 13dp 触控控件精确定位 | 自动扫描未给出可读资源 id | Accessibility Scanner / TalkBack + 布局检查 |
| V2 | `#CF9B34` 实际组件与主题修复后对比度 | 非 Color.kt 字面量 | 截图取色 + 对比度计算器 |
| V3 | TalkBack 完整：布置→打卡→审批→宠物 | 标签债与焦点顺序 | API 30 + API 34 |
| V4 | 密码门 + 进程重建 | Robo 未进 | `adb shell am kill` / 不保留活动 |
| V5 | 证明拍照权限拒绝/允许/重建 | Camera 静态 callback | 真机相机 |
| V6 | 备份坏文件/好文件/失败回滚 | UI 入口补上后 | 仪器测试+手工 |
| V7 | 修复后回归：周日 `firstDayOfWeek` 周报起点 | 当前缺陷已由 Java 最小复现确认；需验证修复不破坏其他 locale | en-US 周日 20:00 + 回归测试 |
| V8 | 深色 + 1.5×/2.0× 字体布局 | 本轮无截图 | 新 Test Lab 矩阵 |
| V9 | Crashlytics 测试崩溃与 mapping | 未接入 | 内测包 |
| V10 | Performance 冷启动/restore trace | 未接入 | Debug+正式采样 |
| V11 | Remote Config 断网缓存与 kill switch | 未接入 | 飞行模式切换 |
| V12 | DDP 试跑成本与设备覆盖 | Test Lab 弃用 | GCP billing 项目 |
| V13 | Play 对 `USE_EXACT_ALARM` 审核态度 | 政策风险 | 内部政策核对/预审 |
| V14 | iOS 通知 Delegate / 真机签名包 | 本轮 Android Robo | 真机 + TestFlight/本地归档 |

---

## 11. 结论

本轮 Robo 证明：在 Pixel 5 / API 30 / 英文环境下，HStudy v3.3.3 **可以**被自动爬虫走过家长配置表层、孩子打卡与专注/宠物激励等主要 UI，且 105 步无执行失败。它**不能**证明积分账本、证明审批、备份恢复、权限与进程重建等家庭日用闭环正确。

Material 3 的“零件”大体合格，短板在 **导航信息架构、表单长度、无障碍 Errors、以及 Firebase 可观测性空窗**。Spark 计划已足够支撑 Crashlytics / Performance / App Distribution / Remote Config 等下一步；同时必须把 Robo 脚本与断言迁出即将关停的 Test Lab，避免 2027 年回归断链。

**一句话**：视觉与爬取“能亮”，业务与无障碍“未证”；优先修 a11y Error、P0 业务断言、崩溃可观测与进程重建，再谈导航重构与 Firebase 增值能力。

---

## 12. 参考

- 证据目录：`D:/game/hstudy-1/.verify-robo-vjl03zzy68r1a/`  
- 源码根：`D:/game/hstudy-1/.worktrees/feature-v333-dynamic-hardening/`  
- [Firebase Pricing](https://firebase.google.com/pricing)  
- [Firebase pricing plans](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans)  
- [Remote Config pricing](https://firebase.google.com/docs/remote-config/pricing)  
- [Test Lab usage quotas](https://firebase.google.com/docs/test-lab/usage-quotas-pricing)  
- [Test Lab deprecation FAQ](https://firebase.google.com/docs/test-lab/migrate-faq)（访问日期 2026-11-29）  
- [Developer Device Platform Overview](https://docs.cloud.google.com/developer-device-platform/overview)  
- [M3 Navigation Bar](https://m3.material.io/components/navigation-bar/guidelines)  
- [Android app accessibility](https://developer.android.com/guide/topics/ui/accessibility/apps)

---

## 13. Qoder 核验记录（2026-11-29）

| 核验项 | 结果 | 证据 |
|---|---|---|
| Cursor 独立报告来源 | 已确认由本地 Cursor Grok 4.6 Medium 生成；Antigravity 额度耗尽后由用户授权接替 | Cursor 会话与本文件头部说明 |
| 代码基准 | `305d49c` 与 worktree `878b805` 代码树完全一致 | `git diff --quiet 305d49c 878b805` 退出码 0 |
| Robo 动作统计 | 105/105 `SUCCESS`；LAUNCH 1、TAP 84、SWIPE 17、TYPE_TEXT 3 | `actions.json` 重新解析 |
| “打转”量化 | 同屏动作 40/105；目的屏 16 命中 14 次、14 命中 7 次 | `actions.json` 重新统计 |
| 路由数量 | `Screen.kt` 含 43 个 `data object` 路由 | `Grep count=43` |
| 低对比度样本 | `#CF9B34` on `#ECE6E3` = **2.0253:1** | WCAG 相对亮度公式复算 |
| 周报周起点 Bug | **已动态复现**：Locale.US 周日 2026-11-29 20:00 → 2026-11-30 00:00 | `WeeklyReportCalendarRepro.java`、`weekly-report-calendar-repro.txt` |
| Firebase 免费额度 | Remote Config Spark 每日 100,000 fetch；Test Lab Spark 每日 10 虚拟 / 5 实体测试 | Firebase 官方定价与配额文档 |
| Test Lab 迁移 | 2027-09-30 关停；DDP 需结算；费率匹配促销至 2027-04-30 | Firebase Test Lab 弃用 FAQ、DDP Overview |
| 无障碍映射修订 | `PomodoroTimer` 的 null 图标配有可见文本，不据此认定为 11 个 Content label 问题；具体控件仍待定位 | `PomodoroTimer.kt:369-505` |

**修订原则**：只保留可由原始制品、源码或官方文档证实的结论；扫描计数与具体控件映射分开表述；不把“可见文本按钮上的装饰图标 `contentDescription=null`”误判为无障碍缺陷。

