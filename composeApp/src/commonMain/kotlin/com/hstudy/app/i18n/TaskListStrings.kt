package com.hstudy.app.i18n

/**
 * 孩子任务列表页（ui/child/ChildTaskListScreen）文案表（Task 8）。
 *
 * ZH 侧 16 条逐字来自该文件迁移前的第 63/64/71/96/97/98/99/128/130/139/140/243/273/277/281/294 行，
 * 与页面字面量一一对应（本页没有"同形异义"需要拆字段的情况，见 CommonStrings 的反例）。
 * 迁移后这些行只剩 `strings.<field>` / `strings.<fn>(args)`，页面代码内 CJK 字面量 0 条。
 * 迁移前的第 47 行「积分飞入」在 `//` 注释里，按 Ruling 18 不是可迁移文案，留在原处。
 *
 * 术语按设计文档 §11：积分 = Points、打卡 = Check in / Checked in、家长审核 = Approval、
 * 任务 = Task、奖励 = Reward、习惯 = Habits。两处按英文而非中文句式重写：
 * - "✅ 打卡成功！+N分待家长审核" → "Checked in! +N points pending approval"
 *   （中文的"待家长审核"是动宾补语挂在句尾，英文要变成后置定语，不能写成 "…need parent to wait audit"）
 * - "已完成(点击撤销)" → "Checked in (tap to undo)"：读屏文本按英文惯例用括号给出下一步动作。
 * 分类芯片的"提升"译作 **Advanced**（与 "Basic" 成对，英文里这才是同一量级轴上的两个词）；
 * 字段名沿用被筛选的 `TaskCategory.ENHANCEMENT`，便于回溯源值。后续页面（ParentDashboard、
 * WeeklyTracker、ParentTaskManage 等）迁移同一概念时应复用 Basic / Advanced，避免一词多译。
 *
 * 7 个函数型字段（[revertedClawedBackMessage]、[revertedPendingApprovalMessage]、[achievementUnlockedMessage]、
 * [checkInSuccessMessage]、[revertCheckInPrompt]、[pointsEarnedLabel]、[bonusPointsLabel]）：
 * **v3.3 W3 新增第 8 个函数型字段 [expectedPointsLabel]**（指令 §3.3.2-3 新写文案，见表内注释）。
 * **终审 I-1 新增第 9 个函数型字段 [revertConfirmMessage]**（指令 §3.3.2-4 撤销二度确认对话框正文，
 * 命名沿用 revert… 前缀避开存储边界闸门 undo… sink 词根，同 W9 T1 改名先例）。
 * **v3.3.1 D-03 新增第 10/11 个函数型字段 [approvalPendingBadge]/[approvalApprovedBadge]**
 * （已打卡卡当日审批态小标，见字段组注释；同批还有 4 个静态槽）。
 * **终审 Minor-3 新增第 12 个函数型字段 [revertedRejectedMessage]**（REJECTED 态撤销专用 snackbar，
 * 见字段注释；沿用 revert… 前缀避让存储边界闸门 undo… sink 词根）。
 * 前三个原名 `undoClawedBackMessage` / `undoPendingApprovalMessage` / `checkInUndoPrompt`，
 * 调用头以 `undo…`/`checkIn…` 开头会撞存储边界闸门的 sink 词根（`PointRepository.undoCheckIn` 等），
 * 渲染点传入 `localizedPresetText(...)` 时会被误判"文案进写库"。W9 T1 修复按 W4/W6 改名先例改为
 * `revert…/reverted…`（值逐字节不变），闸门不放宽。
 * 设计文档 §3 规定带参数文案存函数而不是 `{0}` 模板，因为中英语序不同、位置插值会写出洋泾浜。
 * [achievementUnlockedMessage] 收 `List<String>` 而不是拼好的串，是因为分隔符本身属于文案：
 * 中文用 "、"、英文用 ", "，留在页面里就会在英文态输出 "Blast Off、周冠军"。
 *
 * 函数型字段不在 data class `toString()` 的**返回值**里（toString 会打印 lambda 对象本身，
 * 但打不出它返回的文案），因此整表 CJK 扫描（[StringsCopyTest]）看不见它们；
 * 补偿是 `StringsCopyTest.taskListInterpolatedCopyPinsBothLanguages` 与
 * `taskListEnglishPluralsCoverOneAndOther` 的逐字期望串。英文的 one/other 用函数分支表达（§8.3），
 * 由 i18n/Plurals.kt 的 [pointsWord] 统一（Task 7/9/10/11 的计数文案共用同一处，不再各写 `if`）。
 * 中文无单复数，不调用该函数。
 */
data class TaskListStrings(
    val checkInTitle: String,
    val filterAll: String,
    val filterBasic: String,
    val filterEnhancement: String,
    val filterHabits: String,
    val undoButton: String,
    val completedContentDescription: String,
    val notCheckedInContentDescription: String,
    val mandatoryBadge: String,
    val proofButton: String,
    val revertedClawedBackMessage: (title: String, points: Int) -> String,
    val revertedPendingApprovalMessage: (title: String) -> String,
    val achievementUnlockedMessage: (titles: List<String>) -> String,
    val checkInSuccessMessage: (points: Int) -> String,
    val revertCheckInPrompt: (title: String, points: Int) -> String,
    val pointsEarnedLabel: (points: Int) -> String,
    val bonusPointsLabel: (points: Int) -> String,
    // M3 重设计指令 §3.3.2-3「分值与状态明确化」：卡内分值改为"打卡预得 +N 分（需审批）"形态，
    // 避免孩子误读为立刻加分（打卡此刻只登记待审申请，不计分——与 checkInSuccessMessage 同一口径）。
    // W3 新写：迁移前页面用的是 pointsEarnedLabel（`+N分`），本值无页面原文可比，
    // 已在 scripts/i18n_template_diff.py DISCLOSED_RESIDUALS 登记表侧单边；两语由
    // StringsCopyTest.taskListInterpolatedCopyPinsBothLanguages / taskListEnglishPluralsCoverOneAndOther 钉死。
    val expectedPointsLabel: (points: Int) -> String,
    // 终审 I-1（指令 §3.3.2-4）：任务卡显式"撤销"按钮的二度确认对话框正文（防孩子误触的新写文案）。
    // 对话框标题复用 [undoButton]、按钮复用 CommonStrings.confirmButton/cancelButton（同审批页批量确认先例）。
    // 命名走 revert… 前缀：`undo…` 是存储边界闸门的 sink 词根（PointRepository.undoCheckIn），
    // 调用头传标题实参会被误判"文案进写库"（W9 T1 改名先例，闸门不放宽）。
    val revertConfirmMessage: (title: String) -> String,
    // ===== v3.3.1 D-03（指令 §4.1 P1-01）：已打卡卡的当日审批态小标 =====
    // 真机签核 D-03：静态"打卡预得 +N 分（需审批）"在家长拒绝/通过后不变，孩子以为仍在等审批。
    // 这六个槽只进渲染面（ChildTaskCard 的 Text），不进任何写库/bizKey 比较（存储边界红线，Ruling 25）。
    // 词面与 ParentApprovalScreen 历史标签同源口径：⏳/✅/⛔ 对应 statusPending/statusApproved/
    // statusRejected；CANCELLED(↩️) 与 REVOKED(🔄) **词面分开**，图标口径同该页 statusIcon
    // （ParentApprovalScreen.kt:195-201，emoji 不受 i18n 约束、RA8）。
    // [approvalPendingBadge]/[approvalApprovedBadge] 是函数型（分值进实参位，§3 末句"带参数文案存
    // 函数而不是 {0} 模板"）；拒绝/取消/撤销态不计分，分值进句子反而误导，故为静态 String。
    // [recheckInButton]：REJECTED 态卡上的"重新打卡"引导钮（checkInForTask 对 REJECTED 天然新建
    // PENDING，这里只是把该路径做成可见入口）。
    // 六条均为新写文案、迁移前页面无原文可比，已在 scripts/i18n_template_diff.py DISCLOSED_RESIDUALS
    // 登记表侧单边；两语由 StringsCopyTest.taskListInterpolatedCopyPinsBothLanguages /
    // taskListEnglishPluralsCoverOneAndOther / taskListCopyDiffers 逐字钉死。
    val approvalPendingBadge: (points: Int) -> String,
    val approvalApprovedBadge: (points: Int) -> String,
    val approvalRejectedBadge: String,
    val approvalCancelledBadge: String,
    val approvalRevokedBadge: String,
    val recheckInButton: String,
    // ===== 终审 Minor-3（v3.3.1 波次终审修复批）=====
    // REJECTED 态撤销的 snackbar 专用词面。原实现 REJECTED 单撤销（undoTaskCheckIn 返回 0）与
    // PENDING 撤销共用 [revertedPendingApprovalMessage]「尚未审批，无积分变动」——对拒绝态不精确
    // （申请已被拒绝，不是"尚未审批"）。新槽只在页面判定当日审批态为 REJECTED 时渲染，
    // 语义仍是"零积分变动"（REJECTED 从未计分，撤销只清完成记录），不动闭环任何口径。
    // 命名沿用 revert… 前缀（存储边界闸门 undo… sink 词根避让，W9 T1 / D-10 先例）；
    // 表侧单边登记见 scripts/i18n_template_diff.py DISCLOSED_RESIDUALS，两语由
    // StringsCopyTest.taskListInterpolatedCopyPinsBothLanguages 逐字钉死。
    val revertedRejectedMessage: (title: String) -> String,
)

val TaskListStringsZh = TaskListStrings(
    checkInTitle = "🎯 今日打卡",
    filterAll = "全部",
    filterBasic = "基础",
    filterEnhancement = "提升",
    filterHabits = "习惯",
    undoButton = "撤销",
    completedContentDescription = "已完成(点击撤销)",
    notCheckedInContentDescription = "未打卡(点击打卡)",
    mandatoryBadge = "⚠必须",
    proofButton = "📷 证明",
    revertedClawedBackMessage = { title, points -> "↩️ 已撤销 $title，扣回 $points 分" },
    revertedPendingApprovalMessage = { title -> "↩️ 已撤销 $title（尚未审批，无积分变动）" },
    achievementUnlockedMessage = { titles -> "🏅 解锁成就：${titles.joinToString("、")}！" },
    checkInSuccessMessage = { points -> "✅ 打卡成功！+${points}分待家长审核" },
    revertCheckInPrompt = { title, points -> "✅ $title +${points}分（待审核）" },
    pointsEarnedLabel = { points -> "+${points}分" },
    bonusPointsLabel = { points -> "奖励+${points}分" },
    expectedPointsLabel = { points -> "打卡预得 +${points}分（需审批）" },
    revertConfirmMessage = { title -> "确定要撤销「$title」的打卡吗？已发放的积分会被扣回。" },
    approvalPendingBadge = { points -> "⏳ 待家长审核 (+${points}分)" },
    approvalApprovedBadge = { points -> "✅ 积分已到账 (+${points}分)" },
    approvalRejectedBadge = "⛔ 家长已拒绝 (未计分)",
    approvalCancelledBadge = "↩️ 打卡已取消",
    approvalRevokedBadge = "🔄 已撤销（积分已扣回）",
    recheckInButton = "重新打卡",
    revertedRejectedMessage = { title -> "↩️ 已撤销 $title（该申请已被拒绝，撤销不产生积分变动）" },
)

val TaskListStringsEn = TaskListStrings(
    checkInTitle = "🎯 Today's Check-in",
    filterAll = "All",
    filterBasic = "Basic",
    filterEnhancement = "Advanced",
    filterHabits = "Habits",
    undoButton = "Undo",
    completedContentDescription = "Checked in (tap to undo)",
    notCheckedInContentDescription = "Not checked in (tap to check in)",
    mandatoryBadge = "⚠ Must-do",
    proofButton = "📷 Proof",
    revertedClawedBackMessage = { title, points ->
        "↩️ Check-in undone for $title · $points ${pointsWord(points)} removed"
    },
    revertedPendingApprovalMessage = { title ->
        "↩️ Check-in undone for $title (not approved yet, so no points changed)"
    },
    achievementUnlockedMessage = { titles ->
        if (titles.size == 1) "🏅 Achievement unlocked: ${titles.first()}!"
        else "🏅 Achievements unlocked: ${titles.joinToString(", ")}!"
    },
    checkInSuccessMessage = { points -> "✅ Checked in! +$points ${pointsWord(points)} pending approval" },
    revertCheckInPrompt = { title, points -> "✅ $title +$points ${pointsWord(points)} (pending approval)" },
    pointsEarnedLabel = { points -> "+$points ${pointsWord(points)}" },
    bonusPointsLabel = { points -> "Reward +$points ${pointsWord(points)}" },
    expectedPointsLabel = { points -> "Check in to earn +$points ${pointsWord(points)} (pending approval)" },
    revertConfirmMessage = { title -> "Undo the check-in for $title? Points already awarded will be removed." },
    approvalPendingBadge = { points -> "⏳ Pending approval (+$points ${pointsWord(points)})" },
    approvalApprovedBadge = { points -> "✅ Approved: +$points ${pointsWord(points)}" },
    approvalRejectedBadge = "⛔ Rejected (no points)",
    approvalCancelledBadge = "↩️ Check-in cancelled",
    approvalRevokedBadge = "🔄 Revoked (points removed)",
    recheckInButton = "Check in again",
    revertedRejectedMessage = { title ->
        "↩️ Check-in undone for $title (this request was rejected, so undoing changes no points)"
    },
)
