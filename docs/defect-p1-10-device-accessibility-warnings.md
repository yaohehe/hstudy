# P1-10 真机无障碍审计报出触摸目标与内容标签警告，与 v3.3.4 对外声明冲突

- **编号**：P1-10（接 P1-09）
- **状态**：**复跑后仍 OPEN**（2026-12-23 复跑：警告 9→7→3→**2**、建议 35→33→32→**27**；内容标签警告清零，
  终测的 Point approvals / Today's Check-in 示例消失；触摸目标仍 2 条（Reward store management “+” 7dp 宽、
  Assign today's task 删除按钮 7dp 高），本地模拟器均不可复现；见「复跑（2026-12-23）」一节）
- **来源**：Firebase Test Lab **物理机** Galaxy A13 5G（API 33）Robo 自动测试，
  `matrix-2ekrv42c5snx3` / `matrices/6020366886355403020`，2026-12-17 22:24，矩阵结论**成功**（1 台通过 / 0 失败）
- **上传包**：CI run `49922444084`（head `41cda6c`）的 debug app 包，sha256 `a21f9ba6f887c37c6444da3ba6bb01c74953763fa65bc32ce8f646b2eb7d316e`

## 审计计数（控制台「无障碍」标签页原样读出）

| 问题类型 | 警告 | 不严重 | 提示 |
|---|---|---|---|
| 触摸目标的大小 | **5** | 0 | 0 |
| 内容标签 | **4** | 5 | 4 |
| 低对比度 | 0 | **17** | 0 |
| 实施 | 0 | 0 | 0 |

概览合计：**9 警告 / 22 不严重 / 4 提示 / 35 建议**。

## 为什么这是缺陷而不是一条噪音

站点 v3.3.4 卡片与 `docs/acceptance-v334-stability-remediation.md` 都写了「**48dp 触控**」已整改。
真机审计给出 5 条触摸目标警告 + 4 条内容标签警告，**与该对外声明直接冲突**。
这与刚处理的隐私默认值是同一类问题：**公开陈述与实际行为不符**，不是"审计工具爱报错"。

## 本地量化对照（API 35 模拟器，420dpi → 48dp = 126px）

用 `uiautomator` dump 计算可点击节点尺寸：

| 屏 | 结论 |
|---|---|
| 角色选择 | 0 个低于 48dp |
| 家长控制台 | 未滚动 0 个；**滚动后 2 个低于 48dp**：`183.6×18.7dp`、`183.6×34.7dp`（同一行左右并排） |
| 家长设置（含滚动） | 0 个低于 48dp |
| **孩子端首页（滚动后）** | **存在低于 48dp 的可点击节点**：`131×45dp`、`183×23dp`、`183×29dp` |

孩子端首页未滚动时 4 个可点击节点全部 ≥48dp（最小正好 `48×48dp`），**滚动后暴露出的那批 `×48dp` 小节点里有 3 个高度不足**。这与 Robo 的 5 条警告方向一致。

> 更正：本表上一版记的「家长控制台（含滚动）0 个低于 48dp」是**错的**。那一轮的扫描脚本把
> adb 的序列号参数写成了 `--s`（正确为 `-s`），**每一次 dump 都直接失败并被静默吞掉**，
> 于是得出"没问题"。修正后重扫得到上表的 2 个。<br>
> 该轮家长端遍历只覆盖到 3 屏（目标 22 屏，从子屏返回后复位判定失败即中止），
> **不能**据此认为其余家长端屏幕为 0 违规；本轮也未在本地复现 Robo 的 32dp / 26dp 两条
> （物理机 720×1600 与模拟器 1080×2400 布局宽度不同，且 Dialog 独立窗口不在该遍历路径上）。

## 9 条警告的逐条归属（控制台明细对话框原样读出）

明细列表每行的「查看」动作会打开对话框，其中**逐条给出实测 dp、元素路径与制品截图**
（截图在 GCS：`test-lab-i4zq2ppk1d186-wxizj0hvnnkzw/web-build_20261217_8r1d/a13x-33-en_US-portrait/artifacts/`）。
屏幕一列是把该截图与本机渲染对照后写下的，**不是** Robo 自己标注的屏名。

### 触摸目标的大小（5 条警告，0 不严重 / 0 提示）

| # | 示例数 | 实测 | 元素路径 | 截图 | 屏幕 |
|---|---|---|---|---|---|
| 1 | 14 | 高度 **35dp** | `content/ComposeView[1]/View[1]/View[1]/View[1]/View[1]/View[7]/View[3]` | `92.png`（另 `93.png`、`96.png`） | Reward store management（家长端） |
| 2 | 2 | 高度 **32dp** | `content/ComposeView[1]/View[1]/View[1]/View[1]/View[4]` | `18.png` | Task management（家长端） |
| 3 | 1 | 宽度 **44dp** | `content/ViewGroup[1]/View[1]/View[1]/View[1]/View[1]/View[8]` | `126.png` | Add schedule 对话框 |
| 4 | 5 | 宽度 **7dp** | `content/ComposeView[1]/View[1]/View[1]/View[1]/View[1]/View[7]/View[7]` | `131.png` | Reward store management（家长端） |
| 5 | 1 | 高度 **26dp** | `content/ComposeView[1]/View[1]/View[1]/View[1]/ScrollView[1]/View[11]/View[4]` | `33.png` | My study pet（孩子端） |

### 触摸目标三条（#1 / #4 / #5）的 composable 归属

| # | composable | 判定依据 |
|---|---|---|
| **#1 + #4** | `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentRewardManageScreen.kt` 的 `RewardManageCard` → 类别 `AssistChip(onClick = {}, modifier = Modifier.height(24.dp))`（原 114–118 行） | 见下 |
| **#5** | **不是小控件**：`composeApp/src/commonMain/kotlin/com/hstudy/app/ui/pet/ChildPetScreen.kt` 底部一行装饰商店的 `Buy` `Button`（`heightIn(min = 48.dp)`），被屏幕底边 / Snackbar 裁切 | 见下 |

- **#1 与 #4 是同一个控件**。#1 的示例图（`92.png`、`93.png`、`96.png`）与 #4 的 `131.png` 是同一屏；
  截图里类别 chip 被挤成 "Foo/d"、"Outi/ngs"、"Ite"、"Pr" 这种换行/截断形态。该屏其余可点控件只有
  48dp 的 IconButton 与 FAB，代码里唯一被硬压高度、且 `onClick = {}` 的可点控件就是这个 `AssistChip`：
  标题短时 chip 有宽度但高度被压扁（Robo 记 35dp 高），标题长时被前面的 `Text` 挤到几乎没宽度（Robo 记 7dp 宽）。
- **#5 是裁切，不是可交互目标偏小**：`33.png` 里底部 "Rainbow Paradise / Buy" 的 Buy 钮被
  Snackbar（"Not enough points — 100 needed"）压在下半截；在 API 35 模拟器上把宠物页滚到底，
  同样出现一个被屏幕底边截断的 Buy（`57.9×41.1dp @854,2292-1006,2400`），整个滚动过程仅此一处。
  判定为**工具测量假阳性（裁切边界）**，不是布局缺陷；未删声明，依据留在此处。

补充一条测量机制：本地 `uiautomator` 看这些 chip 是 `58.7×48dp`（M3 的 `minimumInteractiveComponentSize`
把 touch bounds 撑到 48dp），而 Robo 量的是未撑开的布局尺寸（32dp / 35dp / 7dp）——这正是
“本地 0 违规 / Robo 报违规”落差的来源。

### 内容标签（4 条警告；另有 5 不严重 / 4 提示未列入本表）

| # | 示例数 | 元素路径 | 截图 | 屏幕 |
|---|---|---|---|---|
| 6 | 8 | `content/ComposeView[1]/View[1]/View[1]/View[1]/ScrollView[1]/View[6]` | `117.png` | Parent console |
| 7 | 6 | `content/ComposeView[1]/View[1]/View[1]/View[1]/ScrollView[1]/View[1]/EditText[14]` | `119.png` | Assign today's task |
| 8 | 1 | `content/ComposeView[1]/View[1]/View[1]/View[1]/View[7]/View[4]/View[1]` | `38.png` | Today's Check-in（孩子端） |
| 9 | 1 | `content/View[1]/View[1]/View[1]/ScrollView[1]/View[7]` | `68.png` | Edit reward（分类下拉展开态） |

### 内容标签四条（#6–#9）的 composable 归属与修复

四条同属一个形态：可点 / 可编辑节点自身的 `text` 与 `content-desc` 都为空，可见文字只在子 `Text` 节点上
（本地 `uiautomator` dump 复核到同一现象）。按「示例截图 + 源码该屏唯一候选 + 本地 dump」归属：

| # | 屏 / 文件 | composable | 修法 | PR |
|---|---|---|---|---|
| 6 | Parent console `ui/parent/ParentHomeScreen.kt` | `ControlTile`（15 张菜单卡）的 `OutlinedCard(onClick = …)`，及同步逾期 `Card(onClick = …ParentSettings)` | 卡片 modifier 上加 `semantics { contentDescription = spec.title }`（逾期卡用 `strings.syncOverdueTitle(syncDaysAgo)`） | #27 |
| 7 | Assign today's task `ui/parent/ParentAssignTaskScreen.kt` | 4 个 `OutlinedTextField`（title / description / points / note） | 每个加 `semantics { contentDescription = strings.xxxLabel }`（`titleLabel`/`descriptionLabel`/`pointsLabel`/`noteLabel`） | #28 |
| 8 | Today's Check-in `ui/child/ChildTaskListScreen.kt` | 任务卡首个子节点——56dp 圆形打卡钮 `Box`（未打卡态只有 emoji `Text`；完成态已有 `completedContentDescription`） | `TaskListStrings` 新增 `notCheckedInContentDescription`（zh「未打卡(点击打卡)」/ en "Not checked in (tap to check in)"），未打卡态在 `Box` 上挂 `semantics { contentDescription = … }`；并在 `scripts/i18n_template_diff.py` 的 `DISCLOSED_RESIDUALS` 登记（否则 i18n 模板闸门报 1 invented） | #29 |
| 9 | Edit reward 分类下拉 `ui/parent/ParentRewardEditScreen.kt` | `ExposedDropdownMenu` 里 7 个 `DropdownMenuItem`（Robo 的 `…/ScrollView[1]/View[7]` = 第 7 项 "Other"） | 每个 item 加 `semantics { contentDescription = optionLabel }` | #30 |

设备端复验（API 35 模拟器，重装 debug APK 后 dump）：四处改动的可点 / 可编辑节点都多出一个与自身同边界的
子语义节点，`content-desc` 即上表文字；Card 一处 `NAF` 计数由 2 → 0。

**保留的限定**：Compose 把这些 `contentDescription` 放在**子语义节点**上，`uiautomator` 里可点节点自身仍是
`text=""` / `content-desc=""`。Robo 的「无标签」判定是否认子节点的 `content-desc`，只能在同机型 Robo 重跑时确认。

### 从这张表能得到的三条结论

1. **违规重心在家长端，不在孩子端**：9 条里 5 条落在家长端屏（任务管理、奖励商店管理、家长控制台、
   布置今日任务、Edit reward），2 条落在孩子端（宠物页、今日打卡），1 条是日程对话框，1 条是奖励卡片类别 chip
   （后经示例图确认同为 Reward store management）。此前把整改重点放在孩子端功能页族是**方向性误判**。
2. **#4 不是光标**（更正上一版判断）：早先凭 `131.png` 里的小标签猜它是输入框光标，本轮对照源码与
   截图确认它就是被挤窄的类别 `AssistChip`——是真缺陷，且与 #1 同源（见上节）。
3. **#3 与 #9 的根节点不是 `ComposeView`**（分别是 `ViewGroup` / `View`），与截图一致：
   它们位于**独立窗口**（Dialog / 下拉弹出层），不是主导航屏内容。这类节点在 `uiautomator`
   主窗口 dump 里根本扫不到，这解释了上一轮"本地扫到 0"与 Robo 报 5 条之间的落差。

## 本文件**不**声称已经做到的部分（重要）

1. **元素路径不等于可组合项名**。路径只给 `View[n]` 序号；#1 / #4 / #5 与内容标签 #6–#9 已通过
   「示例截图 + 源码里该屏唯一候选控件 + 本地 dump 复现」三元证据归属到具体 composable（见上两节），
   **#2 / #3 的归属仍是推断**（Task management 筛选 chip、Add schedule 的 emoji chip，已按此修复）。
   （更正：先前版本写"控制台明细只给每屏示例数和截图、无法归属"——那是把**分类标题**的无效锚点
   `console.firebase.google.com/#touchTargetSize` 误当成了**行内**「查看」动作。行内动作确实给出 dp 与元素路径。）
2. **按文字定位的自动化导航不可靠**：`Achievement badges`、`study performance`、`Check-in` 三次
   "进入后"的 dump 数据与孩子端首页**逐字节同形**（`184x96dp ×2 + 379x109dp + 48x48dp`），
   说明点击没真正进入子页。
   （更正：后续有一轮"扫描器仍进不去首页"被归因为导航不可靠——**那是不对的**。真因是脚本把
   adb 的序列号参数写成了 `--s`，每次 `dump` 都报 `adb.exe: unknown command --s` 且 stderr 被吞掉。
   上面三次逐字节同形的 dump 来自参数正确的那几轮，所以该观察仍然成立；"因此本文没有按页归属任何违规数"
   一句已被上方的逐条归属表取代。）
3. **一次误报已撤回**：先前记的 `106×24dp 日期节点` 实为
   `com.google.android.apps.nexuslauncher:id/date`（启动器桌面），不是本应用控件。
4. **未跑 Compose 侧的语义审计**：Robo 读的是 `AccessibilityNodeInfo`，而 Compose 会把语义合并到
   父节点，`uiautomator` 的 `clickable` 计数会**低估**真实可点击区域。所以"本地扫到 0"不等于"没有违规"。
   本轮还多了一条具体原因：Dialog / 下拉弹出层是**独立窗口**，主窗口 dump 取不到（见上表 #3、#9）。

## 复测（2026-12-21，同一物理机型）

- matrix `matrix-1kff2n0jvg9ij`（`testlab/histories/bh.580e0f30f049504f/matrices/6971318621825775779`）：
  Galaxy A13 5G / API 33 / en_US / 竖屏，2026-12-21 23:21 开跑，**成功**（45 分 11 秒）
- 制品目录：`web-build_20261221_w55w`（基线为 `web-build_20261217_8r1d`）
- 被测包：`main` `0635af3` 的 `assembleDebug`（含 #25–#30 全部修复），sha256
  `1fbc489cdbaf428e8d49824b377b5d2deb7f713fdff21f799b73e0c1e8af8654`

| 问题类型 | 基线 warnings | 复测 warnings | 变化 |
|---|---|---|---|
| 触摸目标的大小 | 5 | 5 | 35dp×14 已消；其余换形（见下表） |
| 内容标签 | 4 | 2 | Parent console / Assign today's task / Edit reward 三条已消 |
| 低对比度（不严重） | 17 | 17 | 未变 |
| 提示 | 4 | 4 | 未变 |
| **合计** | **35** | **33** | |

### 复测后剩余 7 条（明细对话框读出的 dp / 路径 / 图）

| 类型 | 度量 · 示例数 | 元素路径 | 截图 | 归属 |
|---|---|---|---|---|
| 触摸目标 | 高度 32dp · 1 | `…/View[4]` | `118.png` | Task management 卡片的 `SuggestionChip`（"Advanced" 类别徽章被标题挤成竖排）——上一轮只修了筛选 `FilterChip` |
| 触摸目标 | 宽度 7dp · 1 | `…/View[1]/View[6]/View[7]` | `32.png` | Reward store management 的残留（待定位） |
| 触摸目标 | 高度 26dp · 1 | `…/ScrollView[1]/View[11]/View[4]` | `45.png` | My study pet 的 `Buy` 被 Snackbar / 屏幕底边裁切（与 #5 同一假阳性） |
| 触摸目标 | 高度 26dp · 5 | `…/View[7]/View[5]/View[1]` | `165.png` | **新增**：Today's Check-in 的 Snackbar「Undo」动作钮（`showSnackbar(actionLabel = strings.undoButton)`） |
| 触摸目标 | 宽度 44dp · 2 | `ViewGroup[1]/…/View[1]/View[8]` | `195.png` | Add schedule 对话框里的残留（待定位） |
| 内容标签 | — · 1 | `…/ScrollView[1]/View[2]` | `170.png` | **新增**：My Study（孩子端首页）某节点无标签 |
| 内容标签 | — · 1 | `…/View[7]/View[3]/View[1]` | `185.png` | Today's Check-in 第 3 张卡为**已完成态**——#8 只给未打卡态挂了描述，完成态未挂 |

### 复测后修复

- **32dp · Task management**：`ParentTaskManageScreen` 的任务卡 `SuggestionChip` 加 `minimumTouchTarget()`，
  标题改 `weight(1f, fill = false)` + 省略号，不再把徽章挤成竖排。
- **44dp · Add schedule 对话框**：`HourMinuteStepper` 间距 8→4、数值列宽 52→32，并把 `Time` 标签提到单独一行
  （原一行总宽超出对话框 272dp 的可用宽度，把最后一个步进钮挤到 43.8dp）。
- **26dp×5 · Today's Check-in 的 Snackbar「Undo」**：`ChildTaskListScreen` 改为自定义 Snackbar host 内容，
  动作钮 `TextButton` 加 `minimumTouchTarget()`（本地 dump 由 26dp → 48dp）。
- **内容标签 · 完成态打卡钮**：`ChildTaskListScreen` 打卡钮两种状态都挂 `contentDescription`
  （完成态 `completedContentDescription`），Check 图标去掉重复描述。
- **内容标签 · 孩子端首页**：`HomeCtaCard`、`PetPreviewCard`、错题提醒卡、`StepEntry` 卡、心愿卡、奖励商店卡
  补 `contentDescription`（本地 dump：首页可点卡片现在带 `🎯 Today's must-dos`、`My study pet · Pet Egg` 等）。
- **未修**：7dp · Reward store 残留（本地模拟器未复现该 7dp 元素）；26dp · My study pet（仍按裁切假阳性）。

### 从复测得到的结论

1. **修复有效但不彻底**：35dp 奖励芯片（14 例）与三条内容标签消失；但同类控件还有漏网的
   （Task management 卡的 `SuggestionChip`、Snackbar 动作钮、完成态打卡钮、孩子端首页卡片）。
2. **子语义节点上的 `contentDescription` 对 Robo 是有效的**：Parent Console 卡片、Assign today's task 字段、
   Edit reward 下拉修复前都被报，修复后不再出现在警告里——「Robo 不认子语义节点」的担心不成立。
3. 触摸目标 5 → 5 是**换形**而非没变化：基线那 5 条里能被真正修掉的是 35dp 那一族。

## 终测（2026-12-22，同一物理机型）

- matrix `matrix-8705844594192704779`（`testlab/histories/bh.580e0f30f049504f/matrices/8705844594192704779`）：
  Galaxy A13 5G / API 33 / en_US / 竖屏，2026-12-22 08:12 开跑，**成功**
- 制品目录：`web-build_20261222_4sp4`
- 被测包：`main` `a9075d3` 的 `assembleDebug`（含 #25–#33 全部修复），sha256
  `0bfcba81b3b3de33053baa3ff41458668db6034668402f870eee9916a3695e49`

| 问题类型 | 基线（12-17） | 复测（12-21） | 终测（12-22） |
|---|---|---|---|
| 触摸目标的大小 | 5 | 5 | **2** |
| 内容标签 | 4 | 2 | **1** |
| 低对比度（不严重） | 17 | 17 | 18 |
| 提示 | 4 | 4 | 4 |
| **合计建议** | **35** | **33** | **32** |

复测后修复的 5 项（32dp SuggestionChip、44dp 步进器、Snackbar Undo、完成态打卡钮、孩子端首页卡片）在终测里全部消失。

### 终测后剩余 3 条

| 类型 | 度量 · 示例 | 元素路径 | 截图 | 归属 |
|---|---|---|---|---|
| 触摸目标 | 高度 7dp · 例 1 | `…/View[2]/View[3]/View[7]` | `129.png` | Point approvals（ApprovalCard 子序号 6/7，见下） |
| 触摸目标 | 高度 7dp · 例 2 | `…/View[2]/View[3]/View[6]` | `129.png` | 同上 |
| 触摸目标 | 高度 27dp · 例 3 | `…/View[7]/View[5]/View[1]` | `71.png`（Today's Check-in） | 任务卡里 `📷 Proof` / `↩ Undo` 小 `TextButton`（padding 2–4dp） |
| 触摸目标 | 宽度 7dp · 1 | `…/View[1]/View[6]/View[7]` | `135.png` | Reward store management 残留（本地未复现） |
| 内容标签 | · 2 | `…/View[1]/View[1]` | `88.png` | 孩子端 Reward Store 的 `RewardStoreCard`（`bouncyClickable` 整卡可点、无标签） |

> 说明：Robo 概览里「触摸目标的尺寸 (2)」是两行——第一行 3 个示例（7dp、7dp、27dp 混在一起），第二行 1 个示例
> （宽度 7dp）。把明细对话框里的缩略图逐个点开才看得出 3 个示例的度量并不相同。

### 终测后修复（PR #35，`f9d2f1c` → main `be6a88c`）

- **Point approvals**：卡片头部业务类型 `SuggestionChip(onClick = {})`（默认 32dp）、History 页签 4 个 `FilterChip`
  （32dp）、`撤回通过` `TextButton`（`defaultMinSize(40.dp)`）→ 均加 `minimumTouchTarget()`。
- **Today's Check-in（27dp）**：`📷 Proof` / `↩ Undo` / `重新打卡` 三个 `TextButton`（`contentPadding` 只有 2–4dp）
  → 加 `minimumTouchTarget()`。
- **孩子端 Reward Store（内容标签 ×2）**：`RewardStoreCard` 的 `contentDescription` 设成本地化的奖励名
  （`localizedPresetText(reward.name, …)`）。
- `AccessibilitySourceTest` 同步加断言。

**未解释的疑点**：按本地 dump 的兄弟序号，`View[6]` / `View[7]` 正好是 `ApprovalCard` 的 **Approve / Reject** 按钮——
但这两个按钮在 Robo 截图里约 48–53dp、本地模拟器 dump 也是 48dp（已有 `defaultMinSize(minHeight = 48.dp)`）。
**7dp 这个数没能解释**；#35 覆盖了该屏其余所有低于 48dp 的布局目标，若再跑仍报这条，需要真机层面单独查。

## 复跑（2026-12-23，PR #35 之后，同一物理机型）

- matrix `matrix-1jtpom2mxmu8k`（`testlab/histories/bh.580e0f30f049504f/matrices/5522369651750520946`，
  execution `bs.59a55b10c8150d5d`）：Galaxy A13 5G / API 33 / en_US / 竖屏，2026-12-23 00:12 开跑，**成功**
  （45 分 13 秒；845 次操作 / 9 个 Activity / 146 屏）
- 制品目录：`web-build_20261223_rq86/a13x-33-en_US-portrait/artifacts/`
- 被测包：`main` `be6a88c` 的 `assembleDebug`（含 #25–#35 全部修复；不含 #37 的审批描述文案改动），sha256
  `b6e4f4ac13b1e4ec5344bd7273b41798f6b678c4105b01a8c8ddd19aa4b305f1`，32,007,758 字节

| 问题类型 | 基线（12-17） | 复测（12-21） | 终测（12-22） | 复跑（12-23） |
|---|---|---|---|---|
| 触摸目标的大小 | 5 | 5 | 2 | **2** |
| 内容标签 | 4 | 2 | 1 | **0** |
| 低对比度（不严重） | 17 | 17 | 18 | 16 |
| 提示 | 4 | 4 | 4 | 4 |
| **合计建议** | **35** | **33** | **32** | **27** |

概览「发现了 27 个问题」：error 2 / announcement 21 / info 4；分类表：触摸目标 2/0/0、低对比度 0/16/0、
内容标签 0/5/4、实施 0/0/0。

### 本次变化

- **内容标签警告清零（1 → 0）**：终测剩下的孩子端 Reward Store `RewardStoreCard` 内容标签（PR #35）生效。
- **终测那 3 条触摸目标示例没有再出现**：Point approvals 的两条 7dp 与 Today's Check-in 的 27dp 均消失
  （PR #35 给 SuggestionChip / FilterChip / 撤回通过 / Proof / Undo / 重新打卡 加 `minimumTouchTarget()` 生效）。
- **触摸目标警告仍是 2 条**，示例换成了另外两处（控制台明细对话框逐张点开缩略图读出）：

| 类型 | 度量 · 示例 | 元素路径 | 截图 | 归属 |
|---|---|---|---|---|
| 触摸目标 | 宽度 7dp · 1 个示例 | `android:id/content/ComposeView[1]/View[1]/View[1]/View[1]/View[1]/View[6]/View[7]` | `17.png` | Reward store management 屏右下 “+” FAB（与终测第四条同一条残留） |
| 触摸目标 | 高度 7dp · 3 个示例 | `…/ComposeView[1]/View[1]/View[1]/View[1]/ScrollView[1]/View[3]/View[1]` | `124.png` / `132.png` / `139.png` | Assign today's task 屏；高亮标记在 `Assigned today (1)` 行右侧删除 IconButton 处（截图上被 “Task assigned to your child!” / “Task deleted” snackbar 盖住，只露出顶部一条） |

> 说明：3 个示例的度量均为「高度 7dp」，明细对话框里三个示例显示的元素路径逐字相同；
> 三张截图是同一屏的三次状态（未填表单 / 聚焦 Task title / 已填并出现 “Task deleted” snackbar）。

### 本地复查（API 35 模拟器 420dpi，装 `be6a88c` debug APK）

- Assign today's task 屏通过 UI 布置一条任务后 dump：该行删除按钮 clickable 节点 48×48dp（图标 24dp，
  `contentDescription = Delete`）；四个 `OutlinedTextField` 高 64/88/64/64dp，PR #28 加的
  `contentDescription` 语义节点与输入框同边界；全屏**没有 7dp 高（或宽）的节点**，所有可点节点 ≥ 48dp
  （< 48dp 的只有不可点的 TextView 文本）。
- 因此这条 7dp 在本地布局上复现不了。结合截图里高亮恰好是被 snackbar 遮挡后露出的那一条可见区域，
  **推断** Robo 量到的是遮挡后的可见裁剪高度，而不是真实布局尺寸；Reward store management 的 “+” FAB
  宽度 7dp 同样本地未复现（FAB 56dp）。以上为推断，未经 Robo 规则层面证实。

## 关闭门槛

1. ~~在 PR #35 之后用同一物理机型再跑一次 Robo，确认终测剩余 3 条清零~~ → 2026-12-23 复跑已完成：
   内容标签警告清零，终测 3 条示例（Point approvals 7dp ×2、Today's Check-in 27dp）消失；但触摸目标警告
   仍是 2 条，示例换成 Reward store management “+” FAB（7dp 宽）与 Assign today's task 删除按钮（7dp 高），
   本地模拟器均复现不了。是否接受为 Robo 测量类残留需要证据（例如对 Robo 可见裁剪规则的确认），
   在此之前本项保持 OPEN。

已关闭的门槛：
- 基线复测：2026-12-21 同机型 Robo 重跑完成（9 → 7 warnings、35 → 33 建议；见「复测」一节）。
- 终测：2026-12-22 同机型 Robo 再跑完成（9 → 3 warnings、35 → 32 建议；见「终测」一节）。
- 复跑：2026-12-23 同机型 Robo 再跑完成（9 → 2 warnings、35 → 27 建议；内容标签警告清零，终测 3 条示例消失；
  见「复跑（2026-12-23）」一节）。
- 复测（12-21）后残余的 5 项（32dp SuggestionChip、44dp 步进器、Snackbar Undo、完成态打卡钮、孩子端首页卡片）
  已修（PR #32）并在终测确认消失。
- 终测后剩余 3 条已修（PR #35）。
- 触摸目标 #1 / #4 已归属到 `RewardManageCard` 的类别 `AssistChip`（去掉 `height(24.dp)`、加
  `minimumTouchTarget()`，并让标题 `weight(1f, fill = false)` 不再挤压它），PR #26；复测确认 35dp 已消失。
- #4 不是光标（上一版的猜测已更正）；#5 判定为裁切导致的测量假阳性并留下依据。
- #2 / #3 按推断修复（#25）：Task management 筛选 `FilterChip`、日程对话框 emoji `FilterChip` 与时间步进器。
- 内容标签 #6–#9 已归属到具体 composable 并修复入 main（见上节：PR #27 / #28 / #29 / #30）；
  #8 新增的读屏文案同时在 `scripts/i18n_template_diff.py` 的 `DISCLOSED_RESIDUALS` 登记。

在此之前，站点与验收文档里「48dp 触控」的表述应视为**未完全成立**，v3.3.6 的发布说明需要带上本项。
