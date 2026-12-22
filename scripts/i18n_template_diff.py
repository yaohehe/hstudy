#!/usr/bin/env python3
"""Ruling 20(b) 的等价性证据：迁移前的页面中文模板 与 迁移后的文案表，逐字节比对。

用法（不带参数就复现"番茄钟 + 专注这一整组已迁页面"的等价性，**默认组是自洽的，应当退 0**）：

    python scripts/i18n_template_diff.py                 # 默认组：6 页 × 2 表（Pomodoro/Focus）
    python scripts/i18n_template_diff.py --branch        # 整枝组：全部已迁页面 × 全部四十六张表
    python scripts/i18n_template_diff.py --pages-rev 20bc060 \\
        --page com/hstudy/app/ui/child/ChildHomeScreen.kt \\
        --table com/hstudy/app/i18n/ChildHomeStrings.kt#ChildHomeStringsZh

`--page` 可以写成 `REV:路径`（也可以裸路径，此时用 `--pages-rev`），因为**同一张表可能服务两批
迁移时间不同的页面**：Task 7 的三页在 d336fb8 还是中文，Task 7b 的三页要到 761b24e 才是中文。
默认组就按这个方式把 6 个页面各取自己的迁移前 rev，表取工作区 —— 于是"表里每一条整串都能在
某个页面的迁移前原文里找到，反之亦然"这个命题第一次变得可以被一条命令验证。

哪些东西今天**能**钉回历史位置、哪些**不能**（终审 Minor 2 复核后写死在这里，因为上一版这段给的
`--tables-rev ceaf0f5` 已经跑不通了，见下）：

* **页面侧：可以逐个钉**，而且必须钉——每个页面取**它自己那批任务迁移前**的 rev，这是本命令能成立
  的前提。`--page <rev>:路径` 现给现用；默认组与整枝组的页面 rev 是 [DEFAULT_PAGES] / [BRANCH_PAGES]
  里的常量。这些常量现在**是 CI 的一部分**：`.github/workflows/android.yml` 里这道闸门自终审 D-A 起
  带 `fetch-depth: 0` 并**阻塞**构建，于是"某个钉住的 rev 不在历史里"不再是本地才能发现的问题。
* **表侧：`--tables-rev` 只对"那个 rev 已经含**全部四十六张**表"可用**。限制不来自表侧读取本身，而来自
  [_global_sets]：判断成对登记是否过期时，它**不管这次命令带了哪几张表**，都按 `--tables-rev` 把
  [BRANCH_TABLES] 四十六张全读一遍。阶段 2 W8 的 `EfficiencyReportStrings` / `ParentTutoringAdviceStrings` /
  `AchievementSectionStrings` 三张表是 W8 提交才落进历史的，所以**可用的最早 rev 就是 W8 提交本身**；
  在它之前（W7 收口 7026a15、W6 收口 a5cd674、W5 收口 1e1e382、W4 收口 5d65128、W3 收口 14c4d82、
  W2 收口 aae364e、W1 收口 5deed68、4d28c8e、c3bd94a）一律 `git show …失败`。
  实测（W2 提交之前的工作树）：
      --tables-rev HEAD      -> **1**    `git show HEAD:…/ParentTaskManageStrings.kt 失败`（W2 四张表尚未进历史）
      --tables-rev 4d28c8e   -> **1**    `git show 4d28c8e:…/MistakeStrings.kt 失败`（W1 之前没有错题表）
      --tables-rev c3bd94a   -> **1**    `git show c3bd94a:…/MistakeStrings.kt 失败`（W1 之后最早 rev 前移）
      --tables-rev 41c3d39   -> **1**    `git show 41c3d39:…/ParentGateStrings.kt 失败`
      --tables-rev ceaf0f5   -> **1**    `git show ceaf0f5:…/ChildHomeStrings.kt 失败`
  旧版这段的示例就是最后那条，`d4d441b`（终审第 9 条，引入整枝范围）之后它恒退 1，所以**已删**。
  真要复现某个早期提交的表读数，只能 `git checkout <rev> -- composeApp/src/commonMain/kotlin/
  com/hstudy/app/i18n/` 把表带回工作区再跑、读完还原（那会把页面也一起带回，只能整树复现，
  不是"表取历史 / 页面取现"的混合形态）；`--tables-rev` 做不到。

组合的规矩（Task 9+ 采用前必读）：表侧整串必须能在**这次带进来的页面**里找到原文。
只把一张表的一半页面带进命令，另一半页面拥有的字段就会被报成 `invented` —— 那是命令组合问题，
不是等价性问题。默认组之所以覆盖 6 个页面，是因为 [PomodoroStrings] 与 [FocusStrings] 这两张表
由 Task 7 + Task 7b 共同填写（Ruling 23 不新建第三张表）。

三层比对（都是"集合相等"，不是条数相等）：

* strict —— 只把插值（`$x` / `${…}`）塌成一个"数值位"记号 `⟨$⟩`，**数字格式串原样保留**。
  这层报出"有多少条模板是整串逐字节搬进表里的"，以及"哪几条走了 Ruling 20 的拆分"：
  页面写 `strFormat("%.1f 秒", x)` 而表写 `"$seconds 秒"` 的那一处，在 strict 层就是唯一的不一致，
  它必须被点名而不是被归一化掉（评审 Task 7 时指出：旧脚本的归一化恰好把它显示成"也相同"）。
* [A] —— 再把数字格式串（`%d`、`%02d`、`%.1f` …）也塌成同一个记号，即"数值位在哪都算对齐"，
  比较两边的模板集合是否完全一致（missing = 页面有表里没有，invented = 反过来）。
* [B] —— 去掉所有数值位之后，只比中文文案本身（空格、标点、`·`、emoji 都算文案）。

已知边界（有意为之的局限，别当成 bug；命名与 `scripts/i18n_storage_boundary.py` 的「已知边界」段对齐）：
* 只认非三引号的双引号字面量；本阶段迁移的文件里没有三引号字符串。
* 相邻字符串拼接（`"a" + "b"`）算两条模板，所以中文表里不要写跨行拼接的**中文**值
  （Task 7 的 ZH 表没有；EN 表有，本脚本不读 EN 侧）。
* 注释里的中文按 Ruling 18 不算可迁移文案，脚本会剥掉 `//` 行注释与 `/* */` 块注释。
* 表侧字段名按"字面量前最近的一个 `字段 =`"归属，只为把报错指到具体字段，不参与等价性判定。
* **登记会遮蔽同名的值——已按"字段 / 页面限定"收口（W9 Task 3，L-19）**（终审 D-A/第 4 条点出）：
  [apply_disclosures] 是在三层比对**之前**把登记的文本从两侧集合里摘掉的。**不带限定时按值摘**
  （与阶段 1 完全相同，向后兼容）；带 `table_field`（表名.字段名）或 `page_path`（页面相对路径）时
  **只摘该字段 / 该页面那一次出现**，值若仍被别的字段 / 别的页面持有就留在集合里照旧参与
  [strict]/[A]/[B]。于是"往任一中文表新写一条与之逐字节相同的值"不再会被无声吞掉——它落在
  那批字段声明之外，会被 [A]/[B] 报出来。
  已迁移的条目（W9 Task 3）：六条**两侧同形**的共享词 `取消` / `确定` / `确认` / `删除` / `分` /
  `+⟨$⟩分` 全部 `table_field` 限定到实际持有该值的字段；其中 `分`（6 个字段）与 `+⟨$⟩分`（2 个字段）
  是多字段共有的值，按字段拆成多条登记；三条"页面定值 → 表侧模板"成对登记
  （Task 7b 的 `每专注 5 分钟 = +1 分…` 与 W7 的 `🍎 喂养 (10分)` / `🎾 陪玩 (5分)`）也一并限定到各自的表字段；
  5 个**通用词** page 单边条目（`优秀` / `良好` / `不错` / `起步` / `待开始`，W8 的 LearningScoreCopy）
  加了 `page_path`；W9 T2 的 `日程提醒` 表侧单边条目限定到 `ScheduleAlarmStrings.alarmTitle`。
  仍然按值摘的两类（理由都在条目里）：① **page 单边**条目——值根本不在任何表里（落库 canonical /
  copy 常量 / 注册表值），页面限定的价值只在"该值只出现在一个页面"时成立，W9 只给上面那 5 个通用词
  加了限定，其余条目的值散布在多页或多文件；② 少数**表侧单边**条目（如 `⟨$⟩分`）——同值由同一张表的
  两个同义槽持有，拆条收益低于维护成本，留待后续波次（条目里点名）。
  边界照旧要说清三点：① 只有**整串逐字节相同**才被遮蔽，改成 `取消掉` / `确认。` 这类任何漂移都照旧
  报 `invented` 并退 1（终审修复波次的正对照实测过：改一个中文字 → 默认组 [A] 立即 NO、退 1）；
  ② 带限定的条目不再遮蔽**别的字段 / 别的页面**的同值；③ 整枝组（`--branch`）里这六条是**双边命中**
  （页面确实有同一个词），遮蔽的语义就是"这条披露成立"，风险只在窄组：窄组没有供值的那张表，
  页面侧那一条本来就会被摘掉，表侧再冒出一条同形的就一并消失——这条窄组风险对**未加限定**的条目
  仍然存在。旧的遮蔽实例（`分` 的表侧 scoreUnit 条目在整枝组恒报"（未用到）"）随之消失：字段限定后
  两条各自命中自己的字段，整枝组不再有"未用到"。

退出码：[A]、[B] 与 [strict] 残差三者都成立、且残差全部被"格式串拆分位点"或
**已披露残差表** [DISCLOSED_RESIDUALS] 解释掉，才返回 0。

为什么要有 DISCLOSED_RESIDUALS（Task 7b 第 1 轮审查第 7 条）：原先的退出条件只承认
"数字格式串拆分"这一种残差，于是任何**别的**已披露拆分（单位来自另一张表、两个数字进实参位、
把通用词上收到第三张表）都会让**每一种命令组合**恒退 1。恒红的闸门不会被读，
只会训练后面的 agent 去加 `--max-splits 99`。现在残差分三类，各自有明确出口：
1. 格式串拆分（页面字面量以 `%…` 开头）——自动识别，条数受 `--max-splits` 约束；
2. 已披露的非格式串拆分——必须在 DISCLOSED_RESIDUALS 里成对登记（页面原文 -> 表侧同形模板），
   登记不上或表侧找不到对应模板就退 1（白名单**会过期**，这是刻意的）；
3. 没登记的残差——退 1 并原样打出来，处置方式是"要么改代码，要么按 Ruling 20(d) 披露后再登记"。

`--disclose 页面原文=>表侧模板` 可以临时追加条目（用于新任务的自查），但**默认登记才是长期形态**：
它让下一个人在同一处看到"上一轮披露了什么"。
"""
import argparse
import io
import os
import re
import subprocess
import sys


def _force_utf8_streams():
    """把 stdout/stderr 钉在 UTF-8 上（终审 D-B：修 GBK 崩溃**这一类**，而不是把它写进文档当环境注）。

    本脚本打印中文与 `⟨$⟩` 这类非 ASCII 记号。**只要 stdout 不是真控制台**（管道给 `head`、
    重定向进日志文件、被 CI 的 step 收走），Python 就按 locale 编码写它——本机是 cp936/GBK，
    于是 `print(note)` 撞上 `⟨`（U+27E8）抛 UnicodeEncodeError、**闸门退 1**。症状是"等价性检查红了"，
    根因却是控制台编码，而一个会因环境而恒红的闸门正是本脚本 [DISCLOSED_RESIDUALS] 那段教义
    （"恒红的闸门不会被读"）要避免的形态。改成 UTF-8 后这条崩溃类不再存在，且与 CI 的
    Linux UTF-8 环境同形（同一个脚本、同一种字节）。

    `errors="replace"` 只可能碰到**孤立代理码位**——本脚本的输入都是按 `encoding="utf-8"` 严格读入的
    源文件与 `git show` 的 UTF-8 字节，产不出孤立代理；中文、`⟨$⟩`、emoji 一律原样输出。
    它不是归一化：strict 层的"不许把不一致藏起来"靠的是集合比较，与流的错误处理器无关。

    `reconfigure` 是 Python 3.7+ 的 `TextIOWrapper` 方法；更早的解释器、以及被测试框架换成没有该
    方法的假流（pytest 的 capture）都会走 hasattr 分支直接跳过——那只是退回护栏之前的行为。
    """
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            try:
                stream.reconfigure(encoding="utf-8", errors="replace")
            except (OSError, ValueError, RuntimeError):
                pass


_force_utf8_streams()

SRC_ROOT = "composeApp/src/commonMain/kotlin/"
# 数值位记号：刻意用非汉字字符，否则"只剩插值"的排版串（`"${x}m"`）会被认成中文文案。
VALUE = "⟨$⟩"
CJK = re.compile(r"[一-鿿]")
FORMAT_SPEC = re.compile(r"%[-+ 0#]*[0-9]*(?:\.[0-9]+)?[a-zA-Z]")
FIELD_ASSIGN = re.compile(r"^\s*(\w+)\s*=", re.MULTILINE)

# 默认比对组：番茄钟 + 专注这一整组已迁页面（Task 7 三页 + Task 7b 三页），
# 每个页面取**自己迁移前**的那个 rev，表取工作区。两张表由这两批任务共同填写（Ruling 23），
# 所以页面必须一起带上，否则另一半的字段会被报成 invented。
TASK7_REV = "d336fb8"      # Task 7 迁移前的父提交
TASK7B_REV = "761b24e"     # Task 7b 迁移前的父提交（Ruling 23 的计划提交）
# 下面这些只在**整枝组**用到（见 BRANCH_PAGES），默认组一条都没有改动，所以老命令的行为不变。
TASK4_REV = "6f49951"      # Task 4（角色选择页）迁移前
TASK5_REV = "767711d"      # Task 5（设置页语言分区）迁移前：那一版还没有语言分区
TASK6_REV = "fdf8381"      # Task 6（公共控件）迁移前
TASK8_REV = "2304fa7"      # Task 8（孩子任务列表）迁移前
TASK9_REV = "20bc060"      # Task 9（孩子首页）迁移前
TASK10_HOME_REV = "0c34b79"   # Task 10 家长首页迁移前
TASK10_DASH_REV = "c77f91c"   # Task 10 数据看板迁移前（家长首页那一次已经把它迁走之前）
TASK11_REV = "ad6aa93"     # Task 11（设置页其余 64 条）迁移前
W1_REV = "4d28c8e"        # 阶段 2 W1（错题域）迁移前 = v3.1.0 发布提交
W2_REV = "5deed68"        # 阶段 2 W2（家长任务管理）迁移前 = W1 收口提交
W3_REV = "aae364e"        # 阶段 2 W3（家长积分/审批/奖励）迁移前 = W2 收口提交
W4_REV = "14c4d82"        # 阶段 2 W4（孩子商店/积分/抽奖/成就）迁移前 = W3 收口提交
W5_REV = "5d65128"        # 阶段 2 W5（习惯/目标/日程）迁移前 = W4 收口提交
W6_REV = "1e1e382"        # 阶段 2 W6（心愿/证明/报告/周报）迁移前 = W5 收口提交
W7_REV = "a5cd674"        # 阶段 2 W7（宠物页/预览卡/成长报告阶段名）迁移前 = W6 收口提交
W8_REV = "7026a15"        # 阶段 2 W8（报表/辅导建议/成就区/等级/树/动画/三引擎）迁移前 = W7 收口提交
DEFAULT_PAGES = [
    (TASK7_REV, "com/hstudy/app/ui/common/PomodoroTimer.kt"),
    (TASK7_REV, "com/hstudy/app/ui/focus/ChildFocusStatsScreen.kt"),
    (TASK7_REV, "com/hstudy/app/ui/focus/ChildFocusTrainingScreen.kt"),
    (TASK7B_REV, "com/hstudy/app/ui/focus/ChildPomodoroScreen.kt"),
    (TASK7B_REV, "com/hstudy/app/ui/focus/ChildMemoryTrainingScreen.kt"),
    (TASK7B_REV, "com/hstudy/app/ui/focus/ChildDailyPlanScreen.kt"),
]
DEFAULT_TABLES = [
    ("com/hstudy/app/i18n/PomodoroStrings.kt", "PomodoroStringsZh"),
    ("com/hstudy/app/i18n/FocusStrings.kt", "FocusStringsZh"),
]
WORKTREE = "WORKTREE"
REASON_FROM_CLI = "--disclose 追加的临时条目（没写进脚本，下一个人看不到它，也就不会被复验）"

# ---- 整枝级（branch-wide）比对组：本分支迁移过的**全部**页面 × **全部**文案表 ----
# 为什么需要它（终审第 9 条）：DISCLOSED_RESIDUALS 是在**各任务自己的窄组命令**里登记的，
# 当时那张表只有 18 条、且只有 6 条被默认组消耗，其余 12 条从来没有被任何一条持久命令复验过
# （docs/i18n-stage1-verification.md §6 只记了默认组与设置页那条）。
# 更糟的是原先的"成对登记缺一侧就失败"让**宽组天然不可能绿**：登记成页面单边的共享词
# （`取消` / `确定` / `确认` / `删除` / `分` / `+⟨$⟩分` —— 就是终审 D-A 第 4 条点名的那六条
# **两侧同形**登记）一旦把供值的那张表也带进来，表侧就成了 invented。
# 现在规则改成"两侧都在本次范围 → 两侧都要在；一侧不在本次范围 → 提示但不失败"
# （范围由 [_global_sets] 给出：整枝组的全部页面 / 全部表），于是这一条命令可以长期为绿。
#
# 登记表的当前实况读数（**终审修复复算**，改登记时必须同时改这里）：表里现在 **238 条**
# （9 条双侧成对 + 158 条只看页面 + 71 条只看表侧）。默认组碰到 **6** 条（3 条双侧命中 + 3 条
# "单边在范围"），另外 **232** 条默认组用不到；`--branch` 组碰到 **238 条**、**0** 条"（未用到）"。
# v3.2.0 在 W9 Task 4 的 182 条上新增 Analytics 开关 2 条表侧单边登记 → 182 + 2 = 184。
# v3.3 W1（Antigravity P0-01）在 184 条上新增错题 pending Snackbar 新写文案 5 条（表侧单边：
# gotItPendingMessage / missedPendingMessage / variationPendingMessage / reviewPendingMessage /
# reviewButton「复习+1」）+ 快捷复习旧徽标「复习+3」1 条页面单边 → 184 + 6 = 190（两个组读数实测如上）。
# v3.3 W2（P1-02/P2-01/折叠项 D）在 190 条上新增表侧单边 9 条（ParentApprovalStrings 的
# scoreCancelled/scoreRejected/scorePending/scoreRevoked/historyFilterUndone + ChildPointsStrings.
# typePenalty + ParentPointsStrings.typePenalty + MistakeDetailStrings.gotItButton「(+3)」/
# missedButton「(+1)」）+ 页面单边 2 条（自评按钮旧徽标「(+5)」「(+2)」）→ 190 + 11 = 201
# （两个组读数实测如上：默认组仍 6/195，--branch 201 条、0 条未用到）。
# v3.3 W3（M3 界面重设计 指令 §3.3.1/§3.3.2）在 201 条上新增表侧单边 4 条（ChildHomeStrings.
# pendingApprovalCapsule/ctaTodayMustDoTitle/ctaStartFocusTitle + TaskListStrings.expectedPointsLabel，
# 全部为重设计新写文案、两语由 StringsCopyTest 钉死）→ 201 + 4 = 205（两个组读数实测如上：
# 默认组仍 6/199，--branch 205 条、0 条未用到）。
# v3.3 W4（家长端 M3 重设计 指令 §3.3.3/§3.3.4/§3.3.5）在 205 条上新增表侧单边 28 条
# （ParentApprovalStrings 8 条 typeChip* + 4 条看板/批量钮/对话框；ChildPointsStrings 6 条
# balanceSubtitle/totalEarnedValue/sectionYesterday/sectionWeekEarlier/sectionHistory/tagCheckInUndo；
# ParentHomeStrings 10 条待办横幅/新指标标签/分组标题。sectionToday=「今天」不新增——值已由
# MistakeListStrings.forecastLabels 在表侧集合内，同值同译由 crossTableVocabularyPinned 钉死；
# 家长端两页对 childPoints 新槽全部跨表消费，不重开同值槽）→ 205 + 28 = 233
# （两个组读数实测如上：默认组仍 6/227，--branch 233 条、0 条未用到）。
# v3.3 W5（其余 13 页 M3 统一升级 指令 §3.4）在 233 条上新增表侧单边 4 条
# （ChildRewardStoreStrings.redeemSpendButton「消耗 ⟨$⟩ 积分」兑换钮；ParentDashboardStrings.
# trendSettledLegend/trendPendingLegend 趋势图双图例；GrowthReportStrings.balanceSubPending
# 已结算余额+待审预估副标。全部为重设计新写文案、两语由 pin 测试逐字钉死；旧 redeemButton/balanceSub
# 保留不删，仍与迁移前原文配对）→ 233 + 4 = 237（两个组读数实测如上：默认组仍 6/231，
# --branch 237 条、0 条未用到）。
# 终审修复（I-1，指令 §3.3.2-4 撤销二度确认对话框）在 237 条上新增表侧单边 1 条
# （TaskListStrings.revertConfirmMessage：对话框正文为全新写文案，迁移前页面无此对话框；
# 标题复用 undoButton、按钮复用 CommonStrings.confirmButton/cancelButton，三个槽均已登记、不重开同值槽）
# → 237 + 1 = 238（两个组读数实测如上：默认组仍 6/232，--branch 238 条、0 条未用到）。
# v3.3.1 D-08（心愿存钱罐账本修复 指令 §3.3）在 238 条上新增表侧单边 7 条
# （ChildPointsStrings 4 条：wishDeposit/wishRefund + 两条通用兜底，是"note 只存业务键、文案在明细页
# 派生"的派生槽；ParentWishGoalStrings 3 条：删除确认弹窗标题/正文/退还承诺——旧实现裸删、没有弹窗，
# 所以迁移前页面对这三条没有原文）→ 238 + 7 = 245（两个组读数实测如上：默认组仍 6/239，
# --branch 245 条、0 条未用到）。
# v3.3.1 D-03（任务卡动态审批态 指令 §4.1 P1-01）在 245 条上新增表侧单边 6 条
# （TaskListStrings：approvalPendingBadge/approvalApprovedBadge 函数型分值小标 + approvalRejectedBadge/
# approvalCancelledBadge/approvalRevokedBadge 三个态词面 + recheckInButton 重打卡引导钮——全部为修复
# 新写，迁移前页面（TASK8_REV）没有这些控件）→ 245 + 6 = 251（两个组读数实测：默认组仍 6/245，
# --branch 251 条、0 条未用到）。
# v3.3.1 D-10（家长撤回审批闭环 指令 §4.4）在 251 条上新增表侧单边 5 条
# （ParentApprovalStrings：revokeApprovalButton/revokeConfirmTitle/revokeTerminalMessage 三条静态 +
# revokeConfirmMessage/revokeSuccessMessage 两条函数型（扣回分值进实参位）——历史 APPROVED 卡的撤回
# 钮/弹窗/snackbar 全部为修复新写，修复前页面只读、迁移前后都没有原文可比；两语由
# ParentPointsCopyTest.parentApprovalCopyDiffers / parentApprovalInterpolatedCopyPinsBothLanguages
# 逐字钉死；revokeTerminalMessage 的 EN 提到 points，同步登记进 StringsCopyTest 的
# EN_STATIC_POINTS_MENTIONS 闭集）→ 251 + 5 = 256（两个组读数实测如上：默认组仍 6/250，
# --branch 256 条、0 条未用到）。
# v3.3.1 D-11（超期待审一键清理 指令 §5.2）在 256 条上新增表侧单边 5 条
# （ParentApprovalStrings：staleCleanButton/staleConfirmTitle 两条静态 + stalePendingNote/
# staleConfirmMessage/staleCleanedMessage 三条函数型（笔数进实参位）——看板下方超期提示条/清理钮/
# 二次确认/snackbar 全部为修复新写，修复前页面没有该控件、迁移前后都没有原文可比；静态两条由
# ParentPointsCopyTest.parentApprovalCopyDiffers 断言 ZH≠EN，函数三条由
# parentApprovalInterpolatedCopyPinsBothLanguages 逐字双语钉死（含 EN 单复数）。两条 EN 静态槽
# 不提 points，不进 EN_STATIC_POINTS_MENTIONS 闭集。字段命名统一 stale… 前缀：undo… 是存储边界
# 闸门 sink 词根，文案槽避让（沿 D-10 revoke… / W9 T1 revert… 先例））→ 256 + 5 = 261
# （默认组读数按上文规律为 6/255，--branch 261 条、0 条未用到；实数以闸门运行为准）。
# v3.3.1 终审修复批（Minor-3，REJECTED 撤销词面）在 261 条上新增表侧单边 1 条
# （TaskListStrings.revertedRejectedMessage：REJECTED 态撤销专用 snackbar，本批新写、迁移前页面
# 无原文可比；两语由 StringsCopyTest.taskListInterpolatedCopyPinsBothLanguages 逐字钉死。同批
# Minor-4 只改 staleConfirmMessage 词面（追加「实际笔数以执行时为准」），登记条目 table 串同步
# 更新、条数不增）→ 261 + 1 = 262（实数以闸门运行为准）。
# v3.3.2 D-12（三处里程碑 bonus note 业务键化）不新增条目：**Task 9 那组的前三条页面单边登记**
# （今日学习表现优秀奖励 / 连续打卡⟨$⟩天里程碑奖励 / 每周挑战奖励：本周打卡5天）改成**两侧同形**
# ——note 已改 bonus_* 纯 ASCII 业务键，中文原文逐字节搬进 ChildPointsStrings.bonusExcellent/
# bonusStreak/bonusWeekly 渲染槽（table_field 逐条限定，沿 W9 T3 字段级口径）。--branch 组里
# 这三条由"只摘页面"变成"两侧各摘一次"，仍 0 条未用到；条数不变（262，实数以闸门运行为准）。
# v3.3.2 D-13 fix round 1（复习里程碑与转盘 note 并入 bonus_* 键体系）同样不新增条目：
# W1 组的「连续复习⟨$⟩天里程碑奖励」与 W4 组的「每日幸运抽奖」两条页面单边登记改成**两侧同形**
# （table_field=ChildPointsStrings.bonusReview/bonusLucky，中文原文逐字节进渲染槽，库里改
# 写 bonus_review:/bonus_lucky: 纯 ASCII 键）。--branch 组里这两条由"只摘页面"变成"两侧各摘一次"；
# 条数不变（262，实数以闸门运行为准）。
# W9 Task 3 结束时是 184 条（20 条只看表侧）、默认组 178 条用不到；Task 4 按 Ruling 4 删掉
# PetStrings 的两个死字段槽（`喂养`/`陪玩`）后同步删掉其 2 条表侧单边登记 → 184 - 2 = 182。
# W9 Task 3 之前是 179 条（15 条只看表侧）、整枝组有 1 条"（未用到）"——`分` 的 scoreUnit 表侧条目
# 被双边 `分`/`分` 按值先摘掉而遮蔽；字段限定落地后每条各自命中自己的字段，那 1 条不再出现（L-19
# 收口）。Task 3 新增的 5 条全是 `分` 的同值字段（4 条）与 `+⟨$⟩分` 的第二个槽（1 条），见下面 Task 10 那组。
# 放宽的代价（窄组会遮蔽同形新值）只对**未加限定**的条目仍然成立，已写进文件头「已知边界」。
# W6 那批 18 条 = 示例心愿 6 + 宠物阶段名 8（都只看页面）+ 周报通知正文 4（**只看表侧**：原文只在
# androidMain，闸门不读平台文件，理由逐条写在条目里）。
# W7 那批 9 条 = 账本 note 3（页面单边）+ 定值字面量 4（`积分不足，需要 10/5 分` 页面单边 2 +
# `🍎 喂养 (10分)` / `🎾 陪玩 (5分)` 定值→模板成对 2）+ 裸动词表侧 2（feedLabel/playLabel——
# **W9 Task 4 已删除**：两槽零渲染点，连同比值登记一并清理，本批现计 7 条）。
# W8 那批 95 条 = 三个引擎的 copy 常量 50（TutoringCopy 32 / GoalRecommendationCopy 8 /
# LearningScoreCopy 10，全部页面单边：copy 不是表）+ 注册表 canonical 43（错因名 5 / 等级称号 10 /
# 树阶段名 6 / 成就定义 22，全部页面单边）+ 首页动画条组合串 1（页面单边，emoji+`streakDays`）+
# 报表单位 `⟨$⟩分` 1（**表侧单边**：被 Task 7b 的 page 单边 `⟨$⟩分` 按值先 pop，L-19 遮蔽；
# W9 T3 未加字段限定——该值由 EfficiencyReportStrings 的 focusValue/scoreValue 两个同义槽持有，
# 拆条收益低于维护成本，见条目 reason）。
# 三引擎的 50 条先逐条核对过"copy 文件的 ZH 字面量与页面迁移前 50/50 逐字节一致"，不是漏译放行；
# 行号口径：W8 这批 reason 用 W8_REV（7026a15）坐标。
# W9 那批 1 条 = 日程通知兜底标题 `日程提醒`（**只看表侧**：取用点在 androidMain/ScheduleAlarmReceiver，
# 原文随 W5 迁移前字面量逐字节搬入 ScheduleAlarmStrings.alarmTitle；闸门不读平台文件）。
# W9 Task 3 没有新增"批"，只给既有条目补限定、并把 `分`/`+⟨$⟩分` 按字段拆成多条（见 Task 10 那组）。
#
# 每个页面取**自己那批任务迁移前**的 rev（`git log --format=%h -1 <迁走它的那次提交>^`），
# 同一页面被两批任务先后迁移的（ParentSettingsScreen）就带两个 rev，各取所需的一半原文。
# 出处：Task 4=6f49951、Task 5=767711d、Task 6=fdf8381、Task 7=d336fb8、Task 7b=761b24e、
# Task 8=2304fa7、Task 9=20bc060、Task 10=0c34b79/c77f91c、Task 11=ad6aa93、
# 阶段 2 W1=4d28c8e、W2=5deed68、W3=aae364e、W4=14c4d82、W5=5d65128、W6=1e1e382、W7=a5cd674、
# W8=7026a15（各波"迁移前"= 上一波收口提交）；
# 终审 Ruling 41 的家长密码门=**c3bd94a 的父提交**（写这里时它恰好是 HEAD~1，HEAD 一动就不是了，
# 所以按"迁移那次提交的父提交"这个不变量表述；W7 提交时它是 HEAD~4 = 41c3d39，W8 起不再按相对位置表述）。
# 这些常量现在全部是 CI 契约的一部分：android.yml 的等价性闸门带 fetch-depth: 0 且**阻塞**，
# 任何一个 rev 从历史里消失都会把构建变红（终审 D-A 的 rev 存在性核对逐条走过）。
BRANCH_GATE_REV = "41c3d39"   # 密码门迁移（Ruling 41，c3bd94a）之前的 AppNavGraph
BRANCH_PAGES = DEFAULT_PAGES + [
    (TASK4_REV, "com/hstudy/app/ui/role/RoleSelectScreen.kt"),
    (TASK5_REV, "com/hstudy/app/ui/parent/ParentSettingsScreen.kt"),
    (TASK11_REV, "com/hstudy/app/ui/parent/ParentSettingsScreen.kt"),
    (TASK6_REV, "com/hstudy/app/ui/common/CommonComponents.kt"),
    (TASK8_REV, "com/hstudy/app/ui/child/ChildTaskListScreen.kt"),
    (TASK9_REV, "com/hstudy/app/ui/child/ChildHomeScreen.kt"),
    (TASK10_HOME_REV, "com/hstudy/app/ui/parent/ParentHomeScreen.kt"),
    (TASK10_DASH_REV, "com/hstudy/app/ui/parent/ParentDashboardScreen.kt"),
    (BRANCH_GATE_REV, "com/hstudy/app/ui/navigation/AppNavGraph.kt"),
    # ---- 阶段 2 W1（错题域，W1_REV）----
    (W1_REV, "com/hstudy/app/ui/mistake/ChildMistakeListScreen.kt"),
    (W1_REV, "com/hstudy/app/ui/mistake/ChildMistakeDetailScreen.kt"),
    (W1_REV, "com/hstudy/app/ui/mistake/ChildMistakeAddScreen.kt"),
    (W1_REV, "com/hstudy/app/ui/mistake/ParentMistakeReviewScreen.kt"),
    (W1_REV, "com/hstudy/app/ui/mistake/SpacedRepetition.kt"),
    (W1_REV, "com/hstudy/app/ui/mistake/ReviewReminderReceiver.kt"),
    # ---- 阶段 2 W2（家长任务管理，W2_REV）----
    (W2_REV, "com/hstudy/app/ui/parent/ParentTaskManageScreen.kt"),
    (W2_REV, "com/hstudy/app/ui/parent/ParentTaskEditScreen.kt"),
    (W2_REV, "com/hstudy/app/ui/parent/ParentAssignTaskScreen.kt"),
    (W2_REV, "com/hstudy/app/ui/parent/ParentTaskTemplateScreen.kt"),
    # ---- 阶段 2 W3（家长积分/审批/奖励，W3_REV）----
    (W3_REV, "com/hstudy/app/ui/parent/ParentPointsScreen.kt"),
    (W3_REV, "com/hstudy/app/ui/parent/ParentApprovalScreen.kt"),
    (W3_REV, "com/hstudy/app/ui/parent/ParentRewardEditScreen.kt"),
    (W3_REV, "com/hstudy/app/ui/parent/ParentRewardManageScreen.kt"),
    # ---- 阶段 2 W4（孩子商店/积分/抽奖/成就，W4_REV）----
    (W4_REV, "com/hstudy/app/ui/child/ChildRewardStoreScreen.kt"),
    (W4_REV, "com/hstudy/app/ui/child/ChildLuckyDrawScreen.kt"),
    (W4_REV, "com/hstudy/app/ui/child/ChildPointsScreen.kt"),
    (W4_REV, "com/hstudy/app/ui/child/ChildAchievementsScreen.kt"),
    # ---- 阶段 2 W5（习惯/目标/日程，W5_REV）----
    (W5_REV, "com/hstudy/app/ui/target/ChildDailyTargetScreen.kt"),
    (W5_REV, "com/hstudy/app/ui/schedule/ParentScheduleManageScreen.kt"),
    (W5_REV, "com/hstudy/app/ui/schedule/ScheduleAlarmHelper.kt"),
    (W5_REV, "com/hstudy/app/ui/habit/ChildHabitChallengeScreen.kt"),
    (W5_REV, "com/hstudy/app/ui/habit/ChildGoalTrackerScreen.kt"),
    (W5_REV, "com/hstudy/app/ui/schedule/ChildScheduleTimelineScreen.kt"),
    # ---- 阶段 2 W6（心愿/证明/报告/周报，W6_REV）----
    # 7 个页面 + 1 个 commonMain 接收器。接收器沿用 W1 先例登记（ReviewReminderReceiver.kt 同样在
    # ui/ 下且只取词不渲染）；androidMain 的 platform/WeeklyReportReceiver.kt **不登记**：
    # 闸门只读 commonMain，平台文件里的正文四段（summary/encourage*/fallback）因此只能在
    # DISCLOSED_RESIDUALS 里按"表侧单边"披露，见下面 W6 那组登记条目。
    (W6_REV, "com/hstudy/app/ui/wish/ChildWishGoalScreen.kt"),
    (W6_REV, "com/hstudy/app/ui/wish/ParentWishGoalManageScreen.kt"),
    (W6_REV, "com/hstudy/app/ui/weekly/WeeklyTrackerScreen.kt"),
    (W6_REV, "com/hstudy/app/ui/report/GrowthReportScreen.kt"),
    (W6_REV, "com/hstudy/app/ui/proof/ParentProofReviewScreen.kt"),
    (W6_REV, "com/hstudy/app/ui/proof/ChildProofCaptureScreen.kt"),
    (W6_REV, "com/hstudy/app/ui/proof/PhotoViewerScreen.kt"),
    (W6_REV, "com/hstudy/app/ui/parent/WeeklyReportReceiver.kt"),
    # ---- 阶段 2 W7（宠物页/预览卡/成长报告阶段名，W7_REV）----
    # PetScenes.kt **不登记**：它是数据目录（场景名/价格/emoji 的 canonical 源），页内不渲染
    # 其中的字面量——场景名渲染走 petSceneCopy 注册表、由 PresetRegistryTest 钉覆盖。
    # GrowthReportScreen 已有 W6 条目（上面），再追加 W7 条目取它回接阶段名前的原文。
    (W7_REV, "com/hstudy/app/ui/pet/ChildPetScreen.kt"),
    (W7_REV, "com/hstudy/app/ui/pet/PetState.kt"),
    (W7_REV, "com/hstudy/app/ui/report/GrowthReportScreen.kt"),
    # ---- 阶段 2 W8（效率报表/辅导建议/成就区/等级/树/动画 + 三个引擎文案源，W8_REV）----
    # 六个 UI/组件文件照常按"迁移前"取词；三个引擎 `.kt`（GoalRecommendation / TutoringAdviceEngine /
    # LearningScore）登记为**文案源**：它们的迁移前字面量要么是 canonical 存储/注册表值（学科名、
    # 错因名、等级称号、成就定义），要么搬进了 lang-keyed copy 常量（TutoringCopy /
    # GoalRecommendationCopy / LearningScoreCopy，不是表）。两类都不进 AppStrings，闸门按
    # "页面单边"披露，验证落点是 W8CopyTest 的两语整串 pin——不是闸门能证明的字节等价。
    (W8_REV, "com/hstudy/app/ui/target/GoalRecommendation.kt"),
    (W8_REV, "com/hstudy/app/ui/parent/TutoringAdviceEngine.kt"),
    (W8_REV, "com/hstudy/app/ui/common/LearningScore.kt"),
    (W8_REV, "com/hstudy/app/ui/common/AchievementManager.kt"),
    (W8_REV, "com/hstudy/app/ui/common/LevelSystem.kt"),
    (W8_REV, "com/hstudy/app/ui/common/LearningTree.kt"),
    (W8_REV, "com/hstudy/app/ui/common/Animations.kt"),
    (W8_REV, "com/hstudy/app/ui/parent/ParentTutoringAdviceScreen.kt"),
    (W8_REV, "com/hstudy/app/ui/habit/ChildEfficiencyReportScreen.kt"),
]
BRANCH_TABLES = [
    ("com/hstudy/app/i18n/%s.kt" % n, "%sZh" % n) for n in (
        "RoleStrings", "SettingsStrings", "CommonStrings", "TaskListStrings",
        "PomodoroStrings", "FocusStrings", "ChildHomeStrings",
        "ParentHomeStrings", "ParentDashboardStrings", "ParentGateStrings",
        "MistakeStrings", "MistakeListStrings", "MistakeDetailStrings",
        "MistakeAddStrings", "ParentMistakeReviewStrings", "ReviewReminderStrings",
        "ParentTaskManageStrings", "ParentTaskEditStrings",
        "ParentAssignTaskStrings", "ParentTaskTemplateStrings",
        "ParentPointsStrings", "ParentApprovalStrings",
        "ParentRewardEditStrings", "ParentRewardManageStrings",
        "ChildRewardStoreStrings", "ChildLuckyDrawStrings",
        "ChildPointsStrings", "ChildAchievementsStrings",
        "ChildDailyTargetStrings", "ParentScheduleStrings", "ScheduleAlarmStrings",
        "ChildHabitChallengeStrings", "ChildGoalTrackerStrings", "ChildScheduleTimelineStrings",
        # ---- 阶段 2 W6（W6_REV）----
        "ChildWishGoalStrings", "ParentWishGoalStrings",
        "WeeklyTrackerStrings", "GrowthReportStrings",
        "ParentProofReviewStrings", "ChildProofCaptureStrings",
        "PhotoViewerStrings", "WeeklyReportStrings",
        # ---- 阶段 2 W7（W7_REV）----
        "PetStrings",
        # ---- 阶段 2 W8（W8_REV）----
        # 引擎 copy 文件（TutoringCopy / GoalRecommendationCopy / LearningScoreCopy）**不是表**：
        # 它们是 lang-keyed 常量、不进 AppStrings 聚合根（Ruling 1（W8）），所以不登记。
        "EfficiencyReportStrings", "ParentTutoringAdviceStrings", "AchievementSectionStrings",
    )
]

# 已披露残差的登记处。每条 {"page": 页面原文或 None, "table": 表侧模板或 None, "reason": 披露出处}，
# page / table 至少给一个；两边的键都是**塌掉插值之后**的模板文本。
# **可选限定键（W9 Task 3 / L-19 的收口形状）**：
#   "table_field": "CommonStrings.cancelButton"
#       —— 表侧只从这个字段摘。写**表名.字段名**（不带 Zh 段标记）；[table_templates] 收集出来的是
#          `CommonStringsZh.cancelButton`，比较时两边都经 [_norm_field] 归一化，所以两种写法都认。
#   "page_path": "com/hstudy/app/ui/common/LearningScore.kt"
#       —— 页面侧只从这个文件摘（相对 SRC_ROOT 的路径，与 [BRANCH_PAGES] 里写的一致）。
# 两个键都可省略、也可同时给。省略 = 阶段 1 的**按值**语义（两侧整值摘掉，向后兼容）；
# 带限定时"只摘该字段 / 该文件那一次出现"，值若仍被别的字段 / 页面持有就留在集合里照旧参与
# [strict]/[A]/[B]（实现见 [_pop_table] / [_pop_page]）。
# 只有 Ruling 20(d) 已经在字段 KDoc 里点名披露过的位点才能进这里（任务报告不再是披露落点：`.superpowers/` 是 gitignore 的临时件，plan Ruling 35）。
# 为什么两边可以只写一边：抽取器只收"塌掉插值后仍含汉字"的字面量，
# 所以表侧 `"$minutes$unit"`（塌成 `⟨$⟩⟨$⟩`，一个汉字都没有）根本不会出现在表侧集合里——
# 那种位点只能登记页面侧那一条（单位来自另一张表），而"页面 `${if …}` 内部被子表达式吃掉的"
# 那一条只能登记表侧。两边都登记的那条若只剩一边，就是登记过期，退 1。
# 行号口径：W5 那批 reason 里的行号用迁移前 W5_REV（5d65128）坐标，W6 那批用 W6_REV（1e1e382）坐标，
# W7 那批用 W7_REV（a5cd674）坐标（同样是"迁移前"坐标，所以与 W5 同一套读法）；
# W1–W4 与更早的用写入时工作树坐标。
DISCLOSED_RESIDUALS = [
    {
        "page": "%s分" % VALUE, "table": None,
        "reason": "Task 7b Ruling 20 例外②：durationChip 的单位实参来自 CommonStrings.minuteLabel，"
                  "表侧那条 `$minutes$unit` 塌成 %s%s、不含汉字因此不入集合（见 PomodoroStrings 类注释）。"
                  "Task 11 复用同一条登记：ParentSettingsScreen.kt:275 的 `${cp.totalFocusMinutes}分` "
                  "走 SettingsStrings.progressFocusMinutesValue(n, common.minuteLabel)"
                  % (VALUE, VALUE),
    },
    {
        "page": "每专注 5 分钟 = +1 分（所有时长均有效）",
        "table": "每专注 %s 分钟 = +%s 分（所有时长均有效）" % (VALUE, VALUE),
        "table_field": "PomodoroStrings.pointsPerFocusRule",
        "reason": "Task 7b Ruling 20 例外③：两个数字进实参位，把同行两种 `分` 在结构上分槽"
                  "（见 PomodoroStrings 类注释）。W9 T3 起表侧限定到 PomodoroStrings.pointsPerFocusRule"
                  "（同一中文值只有这一个槽，字段限定不改变命中）",
    },
    {
        "page": None, "table": "（超%s小时）" % VALUE,
        "reason": "Task 7b Ruling 20 例外①：宿主页 :145 的 `…${if (>=60) \"（超…小时）\" else \"\"}` "
                  "整段在页面的插值子表达式里，抽取器把它塌成一个数值位，"
                  "所以这条只在表侧可见（todayFocusSummary / overHoursNote 两个字段）",
    },
    # Task 7b 第 1 轮审查第 8 条：三条通用按钮词从 FocusStrings 上收到 CommonStrings，
    # 中文值逐字节不变，但本命令的表组只有 Pomodoro/Focus 两张表，所以只登记页面侧。
    {"page": "取消", "table": "取消", "table_field": "CommonStrings.cancelButton",
     "reason": "审查第 8 条：上收为 CommonStrings.cancelButton（值未变，出处换了）。"
               "Task 11 复用同一条登记：ParentSettingsScreen.kt:192 与 :431 两处都取 common.cancelButton，"
               "本命令的表组没有 CommonStrings 所以只登记页面侧。"
               "终审 Ruling 41 之后登记成**两侧同形**：整枝组把 CommonStrings 带进表组，"
               "页面侧 AppNavGraph.kt:283（家长密码门）与表侧 cancelButton 都是『取消』，"
               "只登记单边会让宽组把表侧报成 invented（第 9 条点出的结构性恒红）。"
               "W9 T3（L-19）：表侧限定到 CommonStrings.cancelButton——这个中文值在整枝表组里只有"
               "这一个槽，限定后行为不变；页面侧仍是值级（『取消』出现在 10 个页面的 15 处，"
               "没有单一 page_path 可限定）"},
    {"page": "确定", "table": "确定", "table_field": "SettingsStrings.passwordOkButton",
     "reason": "终审 Ruling 41：家长密码门（AppNavGraph.kt:281）的提交按钮复用"
               "SettingsStrings.passwordOkButton（同一个中文值『确定』、同一个语义），不在新表里重开同值槽；"
               "表侧归 SettingsStrings，所以窄组（只带 ParentGateStrings）要靠这条双边登记说明它为什么只在页面侧。"
               "与 CommonStrings.confirmButton 的『确认』是**两个中文值**（差一个字、字节不同），"
               "两侧词形由 StringsCopyTest.settingsOkButtonIsNotTheCommonConfirmButton 钉住。"
               "W9 T3（L-19）：表侧限定到 SettingsStrings.passwordOkButton（该值的唯一持有者）"},
    {"page": "确认", "table": "确认", "table_field": "CommonStrings.confirmButton",
     "reason": "审查第 8 条：上收为 CommonStrings.confirmButton（值未变，出处换了）。"
               "终审第 9 条改成两侧同形登记，宽组（--branch）与窄组都能复验它。"
               "W9 T3（L-19）：表侧限定到 CommonStrings.confirmButton（该值的唯一持有者）；"
               "页面侧仍是值级（『确认』在 ChildMemoryTrainingScreen 与 ParentPointsScreen 两页）"},
    {"page": "删除", "table": "删除", "table_field": "CommonStrings.deleteContentDescription",
     "reason": "审查第 8 条：上收为 CommonStrings.deleteContentDescription（值未变，出处换了）。终审第 9 条改成两侧同形登记。"
               "W9 T3（L-19）：表侧限定到 CommonStrings.deleteContentDescription（该值的唯一持有者）；"
               "页面侧仍是值级（『删除』散布在 8 个页面）"},
    # ---- Task 9（孩子首页）的 5 条残差 ----
    # 前四条源自 Ruling 25 的存储边界：迁移前页面把中文原文直写 DB。**v3.3.2 D-12 后**前三条
    # 改登记成"两侧同形"：note 已业务键化（bonus_* 纯 ASCII，写入点 ui/common/PointRecordBonusNote.kt），
    # 中文原文**逐字节**搬进 ChildPointsStrings 渲染槽（表侧从此有值，页面侧仍是迁移前原文）；
    # 第四条（checkIn description）仍走 CanonicalChildHomeText 常量、不进表（表侧无值 → 页面单边）。
    # 残差条数仍等于"落库原文条数"，多一条就说明有人把存储文案挪回了别处。
    {"page": "今日学习表现优秀奖励", "table": "今日学习表现优秀奖励",
     "table_field": "ChildPointsStrings.bonusExcellent",
     "reason": "Task 9 Ruling 25：ChildHomeScreen.kt:317 传给 adjustPoints(points, note) 的 note 落库。"
               "v3.3.2 D-12 起库里改写 `bonus_excellent:<yyyy-MM-dd>` 业务键，中文原文逐字节进 "
               "ChildPointsStrings.bonusExcellent 渲染派生（两语由 ChildRewardStoreCopyTest 钉死，"
               "旧中文记录 passthrough 不改写）"},
    {"page": "连续打卡%s天里程碑奖励" % VALUE, "table": "连续打卡%s天里程碑奖励" % VALUE,
     "table_field": "ChildPointsStrings.bonusStreak",
     "reason": "Task 9 Ruling 25：:478 的 adjustPoints note。D-12 起库里写 `bonus_streak:<days>`，"
               "days 渲染期插回本模板（同上门派生）"},
    {"page": "每周挑战奖励：本周打卡5天", "table": "每周挑战奖励：本周打卡5天",
     "table_field": "ChildPointsStrings.bonusWeekly",
     "reason": "Task 9 Ruling 25：:514 的 adjustPoints note。D-12 起库里写 `bonus_weekly:<weekStart>`，"
               "本槽无插值位（原文就是定值句），渲染期直接取词（同上门派生）"},
    {"page": "完成布置任务: %s" % VALUE, "table": None,
     "reason": "Task 9 Ruling 25：:586 跨行 checkIn(bizKey, description) 的 description 参与 "
               "PointRepository.kt:256 幂等判等，值留在 CanonicalChildHomeText.assignmentDescription(name)"
               "（D-12 只业务键化三处 adjustPoints note，判等路径按红线不动）"},
    {"page": "+%s分" % VALUE, "table": "+%s分" % VALUE,
     "table_field": "TaskListStrings.pointsEarnedLabel",
     "reason": "Task 9 跨表复用：ChildHomeScreen.kt:567 的 `+${a.points}分` 用 TaskListStrings.pointsEarnedLabel"
               "（同一中文值、同一语义 = 某件事值多少积分），本命令的表组只有 ChildHomeStrings，故只登记页面侧。"
               "W9 T3（L-19）：表侧限定到 TaskListStrings.pointsEarnedLabel；同值的第二个槽"
               "ParentAssignTaskStrings.pointsBadge 由下面那条表侧单边条目单独声明（拆条后整枝组读数不变）"},
    # ---- Task 10（家长首页 / 数据看板）的 2 条残差 ----
    # 家长首页那 59 条是逐字节整串搬进表的（strict 59/59，0 残差），只有仪表盘这一处需要登记。
    {"page": "分", "table": "分", "table_field": "CommonStrings.pointsUnit",
     "reason": "Task 10 Ruling 20 例外（与上面例外②同一类，单位来自另一张表）："
               "ParentDashboardScreen.kt:171 传给 ParentCompareRow(…, unit) 的 `分` 是**分钟**，"
               "迁移后由 CommonStrings.minuteLabel 供值；本命令的表组只有 ParentDashboardStrings，"
               "而那边没有这个值，所以只登记页面侧。评分单位那个 `分`（:142）是**另一个槽**，"
               "见下面那条表侧登记，两者不得合并（由 StringsCopyTest.parentDashboardScoreUnitIsNotPoints 钉住）。"
               "W9 T3（L-19）：表侧限定到 CommonStrings.pointsUnit（积分单位槽）；`分` 这个中文值在整枝表组里"
               "由 **6 个字段**共同持有（pointsUnit / minuteLabel / ChildHome.scoreUnit /"
               " ParentDashboard.scoreUnit / EfficiencyReport.focusUnit / EfficiencyReport.scoreUnit），"
               "因此按字段拆成 6 条登记，下面 5 条各管一个槽——这样任一表新写一条 `分` 都会掉在这 6 条之外、"
               "被 [A]/[B] 报出来。页面侧仍是值级（`分` 出现在 4 个页面共 7 处，语义分属积分/分钟/评分/专注单位，"
               "没有单一 page_path 可限定）"},
    {"page": None, "table": "分", "table_field": "ParentDashboardStrings.scoreUnit",
     "reason": "Task 10 Ruling 20 例外（与上面例外①同一类，只在表侧可见）："
               "ParentDashboardStrings.scoreUnit 是 :142 `${childScore.total}分` 的评分单位槽，"
               "页面写成 `strings.scoreValue(total, strings.scoreUnit)`，"
               "数值位与单位位塌成 `⟨$⟩⟨$⟩`（无汉字、不入页面集合），所以只有表侧有这一条。"
               "W9 T3：本条的字段限定正是为了让它**不再是死条目**——旧行为里它被上一条 `分`/`分` 按值先摘掉，"
               "整枝组恒报「（未用到）」（L-19 的第二个实例）；限定后两条各自命中自己的字段"},
    # `分` 的其余 4 个同值字段（W9 T3 为收口而拆出的表侧单边条目；值级 pop 拆成逐字段 pop 后，
    # 整枝组"分"的最终集合与拆分前逐字节相同——6 个字段全部被摘掉。任何一个字段消失、或新冒出一个
    # 同值字段，都会以"（未用到）"或 [A]/[B] 残差的形式暴露出来）。
    {"page": None, "table": "分", "table_field": "CommonStrings.minuteLabel",
     "reason": "W9 T3/L-19：`分` 的同值槽之一——CommonStrings.minuteLabel（分钟单位，CommonStrings.kt:77，"
               "W8 之后 ParentDashboardStrings.focusMinutesValue / PomodoroStrings.durationChip 等单位由它供值）"},
    {"page": None, "table": "分", "table_field": "ChildHomeStrings.scoreUnit",
     "reason": "W9 T3/L-19：`分` 的同值槽之一——ChildHomeStrings.scoreUnit（评分单位、非积分，"
               "ChildHomeStrings.kt:235 注释里的 :290 出处）"},
    {"page": None, "table": "分", "table_field": "EfficiencyReportStrings.focusUnit",
     "reason": "W9 T3/L-19：`分` 的同值槽之一——EfficiencyReportStrings.focusUnit（增减行单位=分钟，"
               "EfficiencyReportStrings.kt:109，注释里的 :162 出处）"},
    {"page": None, "table": "分", "table_field": "EfficiencyReportStrings.scoreUnit",
     "reason": "W9 T3/L-19：`分` 的同值槽之一——EfficiencyReportStrings.scoreUnit（评分单位、非积分，"
               "EfficiencyReportStrings.kt:115，注释里的 :165 出处）"},
    # `+⟨$⟩分` 的第二个同值槽（同上：拆条后整枝组读数不变，两个字段都被摘掉）。
    {"page": None, "table": "+%s分" % VALUE, "table_field": "ParentAssignTaskStrings.pointsBadge",
     "reason": "W9 T3/L-19：`+N分` 的第二个同值槽——ParentAssignTaskStrings.pointsBadge"
               "（ParentAssignTaskStrings.kt:48 `+${points}分`）；页面侧那一处（ParentAssignTaskScreen.kt:138）"
               "已由 Task 9 的双边登记按值覆盖，本条只声明表侧字段"},
    # ---- Task 11（家长设置页剩余 64 条）----
    # 页面侧只有一条 `⟨$⟩分`（:275 `${cp.totalFocusMinutes}分`，单位来自 CommonStrings.minuteLabel），
    # 与上面 Task 7b 例外②同形，因此由那条登记复用；`取消`（:192 / :431）复用上面审查第 8 条那条。
    # 其余 62 条 strict 层逐字节相同、0 条 missing。
    # 下面四条是**只有表侧**的：语言分区那 6 个字段是 Task 5 为该功能**新写**的文案
    # （`git show 767711d` 的 ParentSettingsScreen 里根本没有语言分区，所以页面侧没有原文可比），
    # 由 Task 11 首次把这张表带进本命令时才暴露。`languageEn` = "English" 不含汉字、不入集合，
    # 所以新写的是 6 个字段里的这 4 条。理由同时写在 SettingsStrings.kt 类注释"语言区新写而非搬来的四条"。
    {"page": None, "table": "🌐 语言",
     "reason": "Task 5 新写文案（迁移前该页没有语言分区，无页面原文可比）：SettingsStringsZh.languageTitle"},
    {"page": None, "table": "跟随系统",
     "reason": "Task 5 新写文案（同上）：SettingsStringsZh.languageSystem"},
    {"page": None, "table": "中文",
     "reason": "Task 5 新写文案 + 自称词（Ruling 6：两种 locale 下同值，见 EN_TABLE_ENDONYMS）："
               "SettingsStringsZh.languageZh"},
    {"page": None, "table": "选择界面显示语言，立即生效。",
     "reason": "Task 5 新写文案（同上）：SettingsStringsZh.languageNote"},
    {"page": None, "table": "版本信息",
     "table_field": "SettingsStrings.versionTitle",
     "reason": "v3.3.4 新增版本信息展示"},
    {"page": None, "table": "隐私与数据说明",
     "table_field": "SettingsStrings.privacySummaryTitle",
     "reason": "v3.3.4 新增本地隐私说明入口"},
    {"page": None, "table": "学习记录、备份和同步文件默认仅保存在本机。开启“分享使用数据”后，才会向 Firebase 上报崩溃诊断、性能和使用统计；不会主动发送任务名称、错题正文、照片或家长密码。通知与闹钟权限可随时在系统设置中撤销。",
     "table_field": "SettingsStrings.privacySummaryBody",
     "reason": "v3.3.4 隐私说明覆盖诊断、性能和系统权限"},
    {"page": None, "table": "知道了",
     "table_field": "SettingsStrings.privacyDialogButton",
     "reason": "v3.3.4 隐私说明对话框确认按钮"},
    {"page": None, "table": "导出备份文件",
     "table_field": "SettingsStrings.exportBackupButton",
     "reason": "v3.3.4 备份导出入口，页面经 strings 字段渲染"},
    {"page": None, "table": "从文件导入备份",
     "table_field": "SettingsStrings.importBackupButton",
     "reason": "v3.3.4 备份导入入口，页面经 strings 字段渲染"},
    {"page": None, "table": "加密这份备份",
     "table_field": "SettingsStrings.exportSecretDialogTitle",
     "reason": "v3.3.5 P0-2 备份加密：导出前索取家长密码的对话框标题"},
    {"page": None, "table": "备份会用家长密码和一次性恢复码共同加锁。输入家长密码即可继续；本机未设家长密码时只使用恢复码。",
     "table_field": "SettingsStrings.exportSecretDialogNote",
     "reason": "v3.3.5 P0-2 备份加密：说明双槽加锁与未设密码时的行为"},
    {"page": None, "table": "解锁这份备份",
     "table_field": "SettingsStrings.importSecretDialogTitle",
     "reason": "v3.3.5 P0-2 备份加密：导入 v2 信封时解锁对话框标题"},
    {"page": None, "table": "这份备份已加密。输入导出时用的家长密码，或那次导出的恢复码，都可以解开。",
     "table_field": "SettingsStrings.importSecretDialogNote",
     "reason": "v3.3.5 P0-2 备份加密：说明密码或恢复码任一可解"},
    {"page": None, "table": "家长密码或恢复码",
     "table_field": "SettingsStrings.secretInputLabel",
     "reason": "v3.3.5 P0-2 备份加密：口令输入框标签（密码与恢复码共用一个框）"},
    {"page": None, "table": "请先输入内容",
     "table_field": "SettingsStrings.secretEmptyError",
     "reason": "v3.3.5 P0-2 备份加密：空口令的行内校验提示"},
    {"page": None, "table": "请抄下恢复码",
     "table_field": "SettingsStrings.recoveryCodeDialogTitle",
     "reason": "v3.3.5 P0-2 备份加密：恢复码展示对话框标题"},
    {"page": None, "table": "忘记家长密码时，这是唯一能打开这份备份的东西。它只显示这一次，应用不会保存。",
     "table_field": "SettingsStrings.recoveryCodeDialogNote",
     "reason": "v3.3.5 P0-2 备份加密：声明恢复码只显示一次且不落库"},
    {"page": None, "table": "我已抄好，导出文件",
     "table_field": "SettingsStrings.recoveryCodeConfirmButton",
     "reason": "v3.3.5 P0-2 备份加密：确认抄写后才真正分享文件"},
    {"page": None, "table": "⚠️ 这是旧版未加密备份，已成功导入。建议重新导出一份加密备份。",
     "table_field": "SettingsStrings.legacyBackupImportedWarning",
     "reason": "v3.3.5 P0-2 备份加密：v1 明文备份导入后的重导出提示"},
    # ---- v3.2.0 Analytics 开关（只有表侧：新写文案，迁移前该页没有此分区）----
    {"page": None, "table": "📊 分享使用数据",
     "reason": "v3.2.0 新写文案（spec §5 开关标题）：SettingsStringsZh.analyticsTitle"},
    {"page": None, "table": "仅统计功能使用次数、界面语言等匿名信息，不含姓名、任务内容或积分明细。关闭后立即停止上报。",
     "reason": "v3.2.0 新写文案（spec §5 采集范围说明）：SettingsStringsZh.analyticsNote"},
    # ---- v3.3.3 Task 7：家庭分享可观察结果（新写文案，迁移前页面没有对应状态）----
    {"page": "✅ 设置已导出，请发送给孩子", "table": "✅ JSON 设置文件已导出",
     "table_field": "SettingsStrings.settingsExportedMessage",
     "reason": "Task 7 将导出与分享拆成两个可观察状态；导出文案不再隐含分享/送达"},
    {"page": "✅ 进度已导出，请发送给家长", "table": "✅ 进度文件已导出",
     "table_field": "ChildHomeStrings.progressExportedMessage",
     "reason": "Task 7 将导出与分享拆成两个可观察状态；导出文案不再隐含分享/送达"},
    {"page": None, "table": "📤 分享面板已打开，尚未确认发送",
     "table_field": "SettingsStrings.sharePresentedMessage",
     "reason": "Task 7 新写文案：家长设置分享面板已呈现，但不声称已送达"},
    {"page": None, "table": "📤 分享面板已打开，尚未确认发送",
     "table_field": "ChildHomeStrings.sharePresentedMessage",
     "reason": "Task 7 新写文案：孩子进度分享面板已呈现，但不声称已送达"},
    {"page": None, "table": "✅ 分享已完成",
     "table_field": "SettingsStrings.shareCompletedMessage",
     "reason": "Task 7 新写文案：平台明确报告分享完成后的家长设置状态"},
    {"page": None, "table": "✅ 分享已完成",
     "table_field": "ChildHomeStrings.shareCompletedMessage",
     "reason": "Task 7 新写文案：平台明确报告分享完成后的孩子进度状态"},
    {"page": None, "table": "↩️ 已取消分享",
     "table_field": "SettingsStrings.shareCancelledMessage",
     "reason": "Task 7 新写文案：家长设置分享被用户取消，与失败/完成区分"},
    {"page": None, "table": "↩️ 已取消分享",
     "table_field": "ChildHomeStrings.shareCancelledMessage",
     "reason": "Task 7 新写文案：孩子进度分享被用户取消，与失败/完成区分"},
    {"page": None, "table": "❌ 分享失败：%s" % VALUE,
     "table_field": "SettingsStrings.shareFailedMessage",
     "reason": "Task 7 新写文案：家长设置导出后的分享/读取失败状态"},
    {"page": None, "table": "❌ 分享失败：%s" % VALUE,
     "table_field": "ChildHomeStrings.shareFailedMessage",
     "reason": "Task 7 新写文案：孩子进度导出后的分享/读取失败状态"},
    {"page": None, "table": "数据库快照：%s；设备名采样：%s（近似摘要）" % (VALUE, VALUE),
     "table_field": "SettingsStrings.progressSnapshotNote",
     "reason": "Task 7 新写文案：进度卡披露 Room 快照时间与 DataStore 设备名采样时间"},
    # ---- v3.3.3 Task 14：手动 JSON 文件同步（删除配对/实时连接承诺）----
    {"page": "📲 家长远程控制", "table": "📲 手动文件同步",
     "table_field": "SettingsStrings.remoteControlTitle",
     "reason": "Task 14 分区改名：只描述已交付的手动文件同步，不宣称远程控制"},
    {"page": "孩子有自己的手机/平板？配对后您可以在自己手机上查看孩子进度、推送任务设置。",
     "table": "在设备间手动同步：导出并分享 JSON 家长设置文件，或在另一台设备导入 JSON 孩子进度文件。",
     "table_field": "SettingsStrings.remoteControlNote",
     "reason": "Task 14 删除配对与推送承诺，改为 JSON 导出、分享、导入的手动流程"},
    {"page": "使用方法", "table": "手动同步方法",
     "table_field": "SettingsStrings.howToTitle",
     "reason": "Task 14 明确手动文件同步操作，不暗示自动连接"},
    {"page": "📤 推送设置：把您配置的任务/奖励发送给孩子设备应用",
     "table": "📤 导出设置：导出 JSON 家长设置文件，并通过系统分享面板发送",
     "table_field": "SettingsStrings.pushStepNote",
     "reason": "Task 14 将推送措辞改为 JSON 文件导出与系统分享"},
    {"page": "📥 查看进度：接收孩子发来的学习进度报告",
     "table": "📥 导入进度：接收孩子分享的 JSON 进度文件，再手动导入",
     "table_field": "SettingsStrings.viewStepNote",
     "reason": "Task 14 明确接收 JSON 文件后手动导入，不描述自动同步"},
    {"page": "💡 传输方式：蓝牙/WiFi直连/微信/邮件等任何方式均可",
     "table": "💡 传输方式：使用系统分享面板发送 JSON 文件，再在另一台设备手动导入",
     "table_field": "SettingsStrings.transportNote",
     "reason": "Task 14 移除实时发现/直连承诺，仅说明实际文件分享入口"},
    {"page": "📤 推送设置给孩子", "table": "📤 导出并分享设置",
     "table_field": "SettingsStrings.pushSettingsButton",
     "reason": "Task 14 按钮与手动 JSON 导出/分享动作一致"},
    {"page": "📥 查看孩子进度", "table": "📥 导入 JSON 进度",
     "table_field": "SettingsStrings.viewProgressButton",
     "reason": "Task 14 按钮与手动导入 JSON 进度文件一致"},
    {"page": "发送家长设置到孩子设备", "table": "导出 JSON 家长设置文件",
     "table_field": "SettingsStrings.exportChooserTitle",
     "reason": "Task 14 标题明确导出 JSON 文件，不宣称自动发送到设备"},
    {"page": "✅ 已获取孩子最新进度", "table": "✅ 已导入孩子 JSON 进度文件",
     "table_field": "SettingsStrings.progressImportedMessage",
     "reason": "Task 14 回执只确认手动导入 JSON 文件，不暗示实时获取"},
    {"page": None, "table": "JSON 进度导入失败：⟨$⟩",
     "table_field": "SettingsStrings.childProgressImportFailedMessage",
     "reason": "Task 14 失败回执明确 JSON 进度文件导入；异常详情仍原样透传"},
    {"page": "密码保护与数据同步", "table": "密码保护与手动 JSON 文件同步",
     "table_field": "ParentHomeStrings.menuSettingsSubtitle",
     "reason": "Task 14 家长首页入口只指向手动 JSON 文件同步"},
    {"page": "点击去同步，保持家长手机与孩子设备数据一致",
     "table": "点击前往设置，通过 JSON 文件手动导出、分享或导入",
     "table_field": "ParentHomeStrings.syncOverdueNote",
     "reason": "Task 14 超期提示改为可执行的手动 JSON 文件操作"},
    {"page": "设备数据已 ⟨$⟩ 天未同步", "table": "已 ⟨$⟩ 天未进行手动同步",
     "table_field": "ParentHomeStrings.syncOverdueTitle",
     "reason": "Task 14 超期标题明确手动同步，不暗示后台自动同步"},
    # ---- v3.3.3 Task 10：完成率口径标签（新写文案，迁移前页面没有来源标注）----
    {"page": None, "table": "口径：当日任务快照",
     "table_field": "ChildGoalTrackerStrings.completionRateSourceLabel",
     "reason": "Task 10 新写文案：每日快照作为完成率分母时显式披露口径；目标/成长/效率/看板共用"},
    {"page": None, "table": "口径：旧数据估算（当前活跃任务）",
     "table_field": "ChildGoalTrackerStrings.completionRateSourceLabel",
     "reason": "Task 10 新写文案：无快照旧日期使用当前活跃任务估算并显式标注，结果限制 0..100"},
    # ---- 阶段 2 W1：Ruling 25 落库原文（页面单边；值不进表）----
    # D-13 fix round 1 起「连续复习⟨$⟩天里程碑奖励」改 bonus_review: 业务键、登记两侧同形（见下），
    # 本组其余条目继续页面单边。
    {"page": "主动回忆-做对", "table": None,
     "reason": "W1 Ruling 25：ChildMistakeDetailScreen.kt:259 reviewMistake(note) 落库，不本地化"},
    {"page": "主动回忆-没记住", "table": None,
     "reason": "W1 Ruling 25：ChildMistakeDetailScreen.kt:272 reviewMistake(note) 落库，不本地化"},
    {"page": "错题复习做对: %s" % VALUE, "table": None,
     "reason": "W1 Ruling 25：ChildMistakeDetailScreen.kt:260 submitApproval description 落库"},
    {"page": "错题复习: %s" % VALUE, "table": None,
     "reason": "W1 Ruling 25：ChildMistakeDetailScreen.kt:273 submitApproval description 落库"},
    {"page": "举一反三思考: %s" % VALUE, "table": None,
     "reason": "W1 Ruling 25：ChildMistakeDetailScreen.kt:339 submitApproval description 落库"},
    {"page": "间隔复习", "table": None,
     "reason": "W1 Ruling 25：ChildMistakeListScreen.kt:131 reviewMistake(note) 落库"},
    {"page": "复习错题：%s" % VALUE, "table": None,
     "reason": "W1 Ruling 25：ChildMistakeListScreen.kt:132 submitApproval description 落库"},
    {"page": "连续复习%s天里程碑奖励" % VALUE, "table": "连续复习%s天里程碑奖励" % VALUE,
     "table_field": "ChildPointsStrings.bonusReview",
     "reason": "W1 Ruling 25：ChildMistakeListScreen.kt:274 adjustPoints note 落库。D-13 fix round 1 起"
               "库里写 `bonus_review:<days>` 业务键，中文原文逐字节进 ChildPointsStrings.bonusReview，"
               "days 渲染期插回本模板（沿 D-12 bonus_streak 同派生；旧中文记录 passthrough）"},
    # ---- 阶段 2 W3：奖励分类 canonical 落库值（页面单边；值不进表，渲染走注册表）----
    # ParentRewardEditScreen 的 categoryOptions 与默认值"其他"是 RewardEntity.category 的落库值
    # （Ruling 25），留在页面；W0 注册表已收录全部 7 条译名，渲染包 localizedPresetText。
    # "其他"与 MistakeStrings.subjectOther 两侧同形自然配平，不需要披露；其余 6 条在此登记。
    {"page": "娱乐", "table": None,
     "reason": "W3 Ruling 25：ParentRewardEditScreen.kt:48 categoryOptions 落库值，不本地化；渲染走注册表"},
    {"page": "美食", "table": None,
     "reason": "W3 Ruling 25：同上（categoryOptions）"},
    {"page": "出行", "table": None,
     "reason": "W3 Ruling 25：同上（categoryOptions）"},
    {"page": "特权", "table": None,
     "reason": "W3 Ruling 25：同上（categoryOptions）"},
    {"page": "实物", "table": None,
     "reason": "W3 Ruling 25：同上（categoryOptions）"},
    {"page": "社交", "table": None,
     "reason": "W3 Ruling 25：同上（categoryOptions）"},
    # ---- 阶段 2 W4：账本 note 字面量（页面单边；值不进表，spec §1 非目标）----
    # adjustPoints / spendPoints 的 note 是落库数据，保持 canonical 中文原样（Ruling 25）。
    # D-13 fix round 1 起「每日幸运抽奖」改 bonus_lucky: 业务键、登记两侧同形（见下），
    # 本组页面单边口径仅剩「兑换：⟨$⟩」一条。
    {"page": "每日幸运抽奖", "table": "每日幸运抽奖",
     "table_field": "ChildPointsStrings.bonusLucky",
     "reason": "W4 Ruling 25：ChildLuckyDrawScreen.kt:117 adjustPoints 账本 note。D-13 fix round 1 起"
               "库里写 `bonus_lucky:<yyyy-MM-dd>` 业务键，本槽无插值位（原文就是定值句），"
               "渲染期直接取词（沿 D-12 bonus_excellent/bonus_weekly 同派生；旧中文记录 passthrough）"},
    {"page": "兑换：⟨$⟩", "table": None,
     "reason": "W4 Ruling 25：ChildRewardStoreScreen.kt:231 spendPoints 账本 note，值留在 Canonical 层"},
    # ---- 阶段 2 W5：页面内预设 canonical 与账本/成就字面量（页面单边；值不进表，渲染走注册表/localizedPresetText）----
    # 日常目标标题 8 里只有 5 条是页面单边：「复习错题」「完成作业」「预习新课」与 PomodoroStrings 的
    # 规范专注目标同值同义、两侧同形自然配平（同 W3「其他」与 MistakeStrings.subjectOther 的先例），
    # 登记反而会把页面侧摘掉、让表侧报 invented，所以不登记——那三条继续由整枝组实际比对。
    # 复盘标签 6：落偏好 canonical（注册表 W5 组收录译文，渲染时本地化）。
    {"page": "专注2个番茄钟", "table": None, "reason": "W5 Ruling 25：ChildDailyTargetScreen.kt:23 dailyTargetDefs 标题，账本 description 用 canonical"},
    {"page": "阅读30分钟", "table": None, "reason": "W5 Ruling 25：同上（dailyTargetDefs）"},
    {"page": "英语听说训练", "table": None, "reason": "W5 Ruling 25：同上（dailyTargetDefs）"},
    {"page": "整理笔记", "table": None, "reason": "W5 Ruling 25：同上（dailyTargetDefs）"},
    {"page": "体育锻炼", "table": None, "reason": "W5 Ruling 25：同上（dailyTargetDefs）"},
    {"page": "今天很专注", "table": None, "reason": "W5 Ruling 25：ChildDailyTargetScreen.kt:310 tagOptions 落偏好 canonical"},
    {"page": "完成了难题", "table": None, "reason": "W5 Ruling 25：同上（tagOptions）"},
    {"page": "复习了错题", "table": None, "reason": "W5 Ruling 25：同上（tagOptions）"},
    {"page": "有点分心", "table": None, "reason": "W5 Ruling 25：同上（tagOptions）"},
    {"page": "时间不够用", "table": None, "reason": "W5 Ruling 25：同上（tagOptions）"},
    {"page": "明天会更好", "table": None, "reason": "W5 Ruling 25：同上（tagOptions）"},
    # 账本 description 模板（canonical，含目标标题/挑战标题）
    {"page": "完成每日目标：⟨$⟩", "table": None, "reason": "W5 Ruling 25：DailyTargetRepository.kt checkIn description（账本 canonical）"},
    {"page": "每日学习目标全部达成奖励", "table": None, "reason": "W5 Ruling 25：DailyTargetRepository.kt checkIn description（账本 canonical）"},
    # v3.3.3 Task 12 新增安全重置/失败提示：迁移前 rev 不存在对应页面原文，按表侧新字段披露。
    {"page": None, "table": "请先处理今天的待审核目标或已领取的全目标奖励，再重新设定目标。",
     "table_field": "ChildDailyTargetStrings.resetBlocked",
     "reason": "v3.3.3 Task 12：每日目标重置被待审申请/已领奖励阻断时的可操作提示"},
    {"page": None, "table": "目标状态更新失败，请重试。",
     "table_field": "ChildDailyTargetStrings.goalUpdateFailed",
     "reason": "v3.3.3 Task 12：每日目标仓库返回失败时的通用重试提示"},
    {"page": "习惯打卡: ⟨$⟩", "table": None, "reason": "W5 Ruling 25：ChildHabitChallengeScreen.kt:87/:102 checkIn description（账本）"},
    # 日程示例标题 5：落库 canonical（注册表 W5 组收录译文）
    {"page": "起床啦", "table": None, "reason": "W5 Ruling 25：ParentScheduleManageScreen.kt:81 示例日程落库标题"},
    {"page": "吃早餐", "table": None, "reason": "W5 Ruling 25：同上（示例日程）"},
    {"page": "开始写作业", "table": None, "reason": "W5 Ruling 25：同上（示例日程）"},
    {"page": "阅读时间", "table": None, "reason": "W5 Ruling 25：同上（示例日程）"},
    {"page": "准备睡觉", "table": None, "reason": "W5 Ruling 25：同上（示例日程）"},
    # 成就解锁 canonical（tryUnlockAchievement 写库参数）
    {"page": "习惯达人", "table": None, "reason": "W5 Ruling 25：ChildHabitChallengeScreen.kt:94 tryUnlockAchievement 写库参数（achievementCopy canonical）"},
    {"page": "完成一个21天挑战", "table": None, "reason": "W5 Ruling 25：同上（成就描述）"},
    # ---- 阶段 2 W6：示例心愿 canonical（页面单边；值不进表，渲染走注册表）----
    # ParentWishGoalManageScreen 的「一键载入示例」把 3 条示例心愿**原样**交给 addGoal（name + description
    # 直接落库，Ruling 25），所以这 6 个值是 canonical、不进文案表；W6 Task 1 已把它们收进
    # PresetRegistry（W6 组 6 条），渲染时包 localizedPresetText —— 与 W3 奖励分类、W5 日程示例同一形态。
    # 登记成页面单边：表侧 ParentWishGoalStrings 只有 hint / nameLabel 里**整句**提到「一台新平板」，
    # 与这 6 个**整串**值不同形，所以表侧没有对应模板可配平（也不想为它造一条同值槽）。
    {"page": "一个小玩具", "table": None,
     "reason": "W6 Ruling 25：ParentWishGoalManageScreen 示例心愿落库值（T2 注册表已收录）"},
    {"page": "存够积分换一个喜欢的小玩具", "table": None,
     "reason": "W6 Ruling 25：ParentWishGoalManageScreen 示例心愿落库值（T2 注册表已收录）"},
    {"page": "一本新书", "table": None,
     "reason": "W6 Ruling 25：ParentWishGoalManageScreen 示例心愿落库值（T2 注册表已收录）"},
    {"page": "去书店选一本喜欢的书", "table": None,
     "reason": "W6 Ruling 25：ParentWishGoalManageScreen 示例心愿落库值（T2 注册表已收录）"},
    {"page": "一台新平板", "table": None,
     "reason": "W6 Ruling 25：ParentWishGoalManageScreen 示例心愿落库值（T2 注册表已收录）"},
    {"page": "存很久的大目标，加油！", "table": None,
     "reason": "W6 Ruling 25：ParentWishGoalManageScreen 示例心愿落库值（T2 注册表已收录）"},
    # ---- 阶段 2 W6：成长报告的宠物阶段名（页面单边；W7 归属，本波原样）----
    # GrowthReportScreen.petStageName 按累计积分在 8 个阶段名里分支，页面侧与分享文本都用它们；
    # 表侧 GrowthReportStrings 只有 reportText 的「🐾 学习宠物：」前缀（阶段名作为实参传入），
    # 所以这 8 条只有页面侧。W7 给出英文阶段名的同时要把它们从这里摘掉（白名单会过期）。
    {"page": "宠物蛋", "table": None,
     "reason": "W6 Ruling 3：GrowthReportScreen.petStageName 阶段名归 W7，本波原样（V-61）"},
    {"page": "刚破壳", "table": None,
     "reason": "W6 Ruling 3：GrowthReportScreen.petStageName 阶段名归 W7，本波原样（V-61）"},
    {"page": "小黄鸡", "table": None,
     "reason": "W6 Ruling 3：GrowthReportScreen.petStageName 阶段名归 W7，本波原样（V-61）"},
    {"page": "小猫咪", "table": None,
     "reason": "W6 Ruling 3：GrowthReportScreen.petStageName 阶段名归 W7，本波原样（V-61）"},
    {"page": "小狐狸", "table": None,
     "reason": "W6 Ruling 3：GrowthReportScreen.petStageName 阶段名归 W7，本波原样（V-61）"},
    {"page": "小狮子", "table": None,
     "reason": "W6 Ruling 3：GrowthReportScreen.petStageName 阶段名归 W7，本波原样（V-61）"},
    {"page": "独角兽", "table": None,
     "reason": "W6 Ruling 3：GrowthReportScreen.petStageName 阶段名归 W7，本波原样（V-61）"},
    {"page": "小神龙", "table": None,
     "reason": "W6 Ruling 3：GrowthReportScreen.petStageName 阶段名归 W7，本波原样（V-61）"},
    # ---- 阶段 2 W6：周报通知正文（**表侧单边**；原文在 androidMain，闸门读不到）----
    # 这四条是整张登记表里第二类"表侧唯一"：WeeklyReportStringsZh 的四个值在迁移前只存在于
    # androidMain/platform/WeeklyReportReceiver.kt（通知正文在**组合期之外**拼，见该表 KDoc:20-24），
    # 而本脚本的页面侧只读 commonMain（SRC_ROOT），平台文件按 plan Task 6「androidMain 不登记」不进来。
    # 于是一个"门"在这四条上是结构性的：commonMain 的 ui/parent/WeeklyReportReceiver.kt 只留下
    # title/body 两个常量（那两条与表侧逐字节相同、正常配对），正文四段没有任何 commonMain 原文可比。
    # 它们不是"新写文案"而是**逐字节搬运**：独立的三条（encourageLow/Good、fallback）与原文同一字节；
    # summary 在原文里是 buildString 两次 append 的拼接（:41-42），表里是一条整串——**拼接结果**逐字节
    # 相同，但模板形状不同（抽取器把两次 append 算两条），所以即使把平台文件登记成页面也对不上。
    # 登记形态沿用 Task 5 那五条"迁移前无页面原文可比"的表侧单边先例；验证落点是 WishCopyTest
    # 的两语整串钉死（weeklyReportSummaryPinsBothLanguages）+ 该表 KDoc 的逐行出处。
    {"page": None,
     "table": "📊 孩子本周学习周报：打卡⟨$⟩次 · 专注⟨$⟩分钟 · 复习⟨$⟩道错题 · 获得⟨$⟩积分",
     "reason": "W6 T5：正文主体原文在 androidMain/platform/WeeklyReportReceiver.kt:41-42（buildString 两次 "
               "append 的拼接），闸门只读 commonMain、平台文件不登记，故只在表侧可见；"
               "拼接结果逐字节相同，验证由 WishCopyTest.weeklyReportSummaryPinsBothLanguages 钉死"},
    {"page": None, "table": "。本周学习较少，多鼓励孩子加油！",
     "reason": "W6 T5：空周分支原文 androidMain/platform/WeeklyReportReceiver.kt:43（逐字节搬入），"
               "闸门读不到平台文件，故只在表侧可见"},
    {"page": None, "table": "。继续保持，稳步进步！",
     "reason": "W6 T5：非空周分支原文 androidMain/platform/WeeklyReportReceiver.kt:44（逐字节搬入），同上"},
    {"page": None, "table": "📊 孩子本周学习周报已生成，打开 App 查看详细报告。",
     "reason": "W6 T5：catch 兜底原文 androidMain/platform/WeeklyReportReceiver.kt:53（逐字节搬入），同上"},
    # ---- 阶段 2 W7：宠物页账本 note 与未参与模板塌缩的页面字面量 ----
    # Ruling 25：三条 spendPoints 账本 note 保持 canonical 中文原样、不进 PetStrings（V-65）。
    # 另四条是页面上的"定值数字"字面量（10/5 分、10分/5分按钮）：它们逐字节不进表，
    # 表侧对应的是带 ⟨$⟩ 数值位的函数型模板，strict 层塌缩不了 10/5 这类裸数字，
    # 所以只能在披露表里按"页面定值 → 表侧模板"或页面单边登记（同 W5「目标标题」的形态）。
    # reason 里的行号用迁移前 W7_REV（a5cd674）坐标。
    {"page": "喂养宠物", "table": None,
     "reason": "W7 Ruling 25：ChildPetScreen.kt:210 spendPoints(10, \"喂养宠物\") 账本 note，值留在 Canonical 层"},
    {"page": "陪宠物玩耍", "table": None,
     "reason": "W7 Ruling 25：ChildPetScreen.kt:225 spendPoints(5, \"陪宠物玩耍\") 账本 note，值留在 Canonical 层"},
    {"page": "购买宠物场景：⟨$⟩", "table": None,
     "reason": "W7 Ruling 25：ChildPetScreen.kt:361 spendPoints(scene.price, \"购买宠物场景：${scene.name}\") "
               "账本 note，内嵌 canonical 场景名，值留在 Canonical 层"},
    # 两条 snackbar 定值：表侧 notEnoughPoints 的 ⟨$⟩ 数值位与场景购买处（:358 的
    # "${scene.price}"）正常配对，所以这里只登记页面侧的两个定值，不能把表侧模板也摘掉。
    {"page": "积分不足，需要 10 分", "table": None,
     "reason": "W7：ChildPetScreen.kt:207 的定值字面量，迁移后走 PetStrings.notEnoughPoints(10)；"
               "strict 层不塌裸数字 10，故与带 ⟨$⟩ 位的表模板不同形（表侧模板由 :358 的动态版本配对）"},
    {"page": "积分不足，需要 5 分", "table": None,
     "reason": "W7：ChildPetScreen.kt:222 的定值字面量，迁移后走 PetStrings.notEnoughPoints(5)，同上"},
    {"page": "🍎 喂养 (10分)", "table": "🍎 喂养 (⟨$⟩分)", "table_field": "PetStrings.feedButton",
     "reason": "W7：ChildPetScreen.kt:218 的定值按钮字面量 → PetStrings.feedButton(cost)；"
               "10 是裸数字、不被格式串塌缩，登记成页面定值与表侧模板成对。"
               "W9 T3（L-19）：表侧限定到 PetStrings.feedButton（该模板的唯一持有者）"},
    {"page": "🎾 陪玩 (5分)", "table": "🎾 陪玩 (⟨$⟩分)", "table_field": "PetStrings.playButton",
     "reason": "W7：ChildPetScreen.kt:233 的定值按钮字面量 → PetStrings.playButton(cost)，同上。"
               "W9 T3（L-19）：表侧限定到 PetStrings.playButton（该模板的唯一持有者）"},
    # 两条表侧单边（裸动词槽 feedLabel/playLabel）曾在此登记，W9 Task 4（Ruling 4）随
    # PetStrings 的死字段删除一并移除：两槽零渲染点，表里不再有这个值，登记留着只会恒报过期。
    # ---- 阶段 2 W8：三引擎/等级/树/成就区的页面单边值（值不进表，渲染走 copy 常量或注册表）----
    # W8 把三个引擎（GoalRecommendation / TutoringAdviceEngine / LearningScore）登记为**文案源**：
    # 它们迁移前的 50 条文案逐字节搬进 lang-keyed copy 常量（TutoringCopy 32 / GoalRecommendationCopy 8 /
    # LearningScoreCopy 10，Ruling 1（W8））。copy 常量不是表，闸门只读表，所以只能按页面单边披露。
    # 这不是"漏译被放行"：三个 copy 文件的 ZH 字面量与这里的 50 条一一对应（T4 复算 50/50，0 缺），
    # 两语整串由 W8CopyTest 的三组 pin 钉死。同理，等级称号（10）/ 树阶段名（6）/ 成就定义（22）
    # 是 canonical 目录值，显示走 levelTitleCopy / treeStageCopy / achievementCopy（Ruling 2（W8）与 W0 注册表），
    # 5 个错因名是写库/分支 canonical（MistakeStrings 只有学科名、没有错因名），全部注册表覆盖。
    # 行号口径：本节 page 侧取 W8_REV（7026a15）坐标。
    # ---- goal（8 条）----
    {"page": "⟨$⟩掌握率仅⟨$⟩%，是薄弱科目，建议重点复习", "table": None, "reason": "W8 Ruling 1（W8）：GoalRecommendation 理由模板 → GoalRecommendationCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "劳逸结合，运动能让大脑更专注、记忆更牢固", "table": None, "reason": "W8 Ruling 1（W8）：GoalRecommendation 理由模板 → GoalRecommendationCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "按时完成作业是巩固课堂知识的基础", "table": None, "reason": "W8 Ruling 1（W8）：GoalRecommendation 理由模板 → GoalRecommendationCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "最近专注较少（⟨$⟩分钟），多专注能提升效率", "table": None, "reason": "W8 Ruling 1（W8）：GoalRecommendation 理由模板 → GoalRecommendationCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "最近还没专注记录，用番茄钟开始高效学习吧", "table": None, "reason": "W8 Ruling 1（W8）：GoalRecommendation 理由模板 → GoalRecommendationCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "有⟨$⟩道错题到了复习时间，按遗忘曲线及时复习记得更牢", "table": None, "reason": "W8 Ruling 1（W8）：GoalRecommendation 理由模板 → GoalRecommendationCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "还有⟨$⟩道错题未掌握，建议今天攻克2-3道", "table": None, "reason": "W8 Ruling 1（W8）：GoalRecommendation 理由模板 → GoalRecommendationCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "错题掌握不错，课外阅读能拓展知识面、提升理解力", "table": None, "reason": "W8 Ruling 1（W8）：GoalRecommendation 理由模板 → GoalRecommendationCopy（非表值，两语 pin 见 W8CopyTest）"},
    # ---- tut（32 条）----
    {"page": "⟨$⟩是薄弱科目（掌握率⟨$⟩%）", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "专注力保持", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "专注力培养", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "习惯养成激励", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "做孩子的'学习合伙人'而非'监工'", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "多关注努力过程而非只看分数；孩子遇到困难时先共情再引导；每天留一点时间听孩子讲讲今天学了什么，'输出'是最好的'输入'。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "好习惯正在养成中！及时肯定孩子的坚持（口头表扬比物质奖励更有效），帮助孩子把'坚持'内化为习惯，避免中断。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "孩子专注表现不错（最近⟨$⟩分钟）", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "孩子已连续打卡⟨$⟩天", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "孩子最常因‘审题错误’出错。建议：培养孩子读题时圈出关键条件和问题的习惯，看清要求再动笔；审题能力需要刻意练习。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "孩子最常因‘方法不会’出错。建议：帮孩子总结同类题的解题套路，多看例题学习标准方法；建立‘题型-方法’对应，遇到新题先想属于哪类。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "孩子最常因‘概念不清’出错。建议：回归课本把基础概念真正弄懂，让孩子用自己的话讲出概念含义；概念不清就刷题是无效的，先理解再练习。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "孩子最常因‘粗心马虎’出错。建议：培养做完检查的习惯，平时练习限时完成模拟考试节奏；粗心往往是熟练度不够，基础题要多练到自动化。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "孩子最常因‘计算错误’出错。建议：草稿纸写工整、关键步骤验算；每天少量计算练习提升准确率，计算熟练度需要积累。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "孩子最常因「⟨$⟩」出错（⟨$⟩次）", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "孩子最近专注时长偏少", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "帮助孩子建立学习规律", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "建议和孩子一起分析薄弱环节的具体原因，是基础不牢还是粗心，针对性地制定改进计划。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "建议和孩子一起分析错题的具体原因，针对性地制定改进计划。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "建议和孩子一起固定每天的学习时间和流程，从'小目标'开始（如每天打卡2-3个任务），达成后及时鼓励，慢慢建立学习节奏感。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "建议每天固定15分钟陪孩子复习错题，用'遮住答案先回想'的方式效果最好。错题是提分最快的突破口，坚持清零进步明显。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "建议用番茄钟（25分钟专注+5分钟休息）帮助孩子进入专注状态；学习时段收走手机等干扰物，营造安静环境；专注后给予肯定，逐步延长专注时间。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "数学薄弱建议：每天陪孩子做2-3道基础题巩固概念，重视错题重做而非刷难题；让孩子把解题思路讲给你听，'讲题'能暴露理解漏洞。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "科学薄弱建议：多联系生活实际讲解原理，有条件一起做小实验；让孩子画出知识导图，理解比死记硬背更重要。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "继续保持！可以在孩子黄金专注时段安排较难的学习任务，效率更高。专注时尽量不打扰孩子。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "英语薄弱建议：每天15分钟听力磨耳朵，陪孩子大声朗读培养语感；单词用'少量多次'记忆法，结合图片/场景记忆更牢固。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "薄弱科目辅导", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "语文薄弱建议：加强每日阅读积累，陪孩子朗读课文培养语感；字词基础每天听写巩固，作文多鼓励、少批评，先肯定再提建议。", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "辅导心态建议", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "还有⟨$⟩道错题未掌握", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "错因针对辅导", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "错题复习督促", "table": None, "reason": "W8 Ruling 1（W8）：TutoringAdviceEngine 文案 → TutoringCopy（非表值，两语 pin 见 W8CopyTest）"},
    # ---- score（10 条）----
    # W9 T3（L-19）：5 个**通用单词**（优秀/良好/不错/起步/待开始）加 `page_path` 限定到
    # ui/common/LearningScore.kt——这 5 个值在迁移前只出现在这一个文件（W8_REV 取证：5 个值各 1 处，
    # 见 [BRANCH_PAGES] 的 LearningScore.kt 条目），限定后摘除范围从"整棵页面集合"缩到"这个文件"，
    # 将来任一别的页面写出同词不会再被无声摘掉。另外 5 条是整句鼓励语（逐字节长句，遮蔽风险可忽略），
    # 保持值级。
    {"page": "不错", "table": None, "page_path": "com/hstudy/app/ui/common/LearningScore.kt", "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）。W9 T3：page_path 限定到 LearningScore.kt（L-19）"},
    {"page": "不错的开始！专注和复习还能再加把劲！", "table": None, "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "今天学习超棒！全面发展，继续保持！", "table": None, "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "今天表现很好！再坚持一下就完美了！", "table": None, "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "优秀", "table": None, "page_path": "com/hstudy/app/ui/common/LearningScore.kt", "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）。W9 T3：page_path 限定到 LearningScore.kt（L-19）"},
    {"page": "已经迈出一大步！继续完成更多任务吧！", "table": None, "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "待开始", "table": None, "page_path": "com/hstudy/app/ui/common/LearningScore.kt", "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）。W9 T3：page_path 限定到 LearningScore.kt（L-19）"},
    {"page": "新的一天，从完成第一个任务开始吧！", "table": None, "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）"},
    {"page": "良好", "table": None, "page_path": "com/hstudy/app/ui/common/LearningScore.kt", "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）。W9 T3：page_path 限定到 LearningScore.kt（L-19）"},
    {"page": "起步", "table": None, "page_path": "com/hstudy/app/ui/common/LearningScore.kt", "reason": "W8 Ruling 1（W8）：LearningScore 等级/鼓励语 → LearningScoreCopy（非表值，两语 pin 见 W8CopyTest）。W9 T3：page_path 限定到 LearningScore.kt（L-19）"},
    # ---- err（5 条）----
    {"page": "粗心马虎", "table": None, "reason": "W8 Ruling 25/注册表：错因名 canonical（注册表覆盖，非表值）"},
    {"page": "概念不清", "table": None, "reason": "W8 Ruling 25/注册表：错因名 canonical（注册表覆盖，非表值）"},
    {"page": "方法不会", "table": None, "reason": "W8 Ruling 25/注册表：错因名 canonical（注册表覆盖，非表值）"},
    {"page": "审题错误", "table": None, "reason": "W8 Ruling 25/注册表：错因名 canonical（注册表覆盖，非表值）"},
    {"page": "计算错误", "table": None, "reason": "W8 Ruling 25/注册表：错因名 canonical（注册表覆盖，非表值）"},
    # ---- lvl（10 条）----
    {"page": "传奇学者", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    {"page": "勤奋小学徒", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    {"page": "学习之星", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    {"page": "学习新手", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    {"page": "学习达人", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    {"page": "学神", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    {"page": "学霸少年", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    {"page": "知识探索者", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    {"page": "知识王者", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    {"page": "超级学霸", "table": None, "reason": "W8 Ruling 25/注册表：等级称号 canonical（levelTitleCopy 覆盖，非表值）"},
    # ---- tree（6 条）----
    {"page": "发芽", "table": None, "reason": "W8 Ruling 25/注册表：树阶段名 canonical（treeStageCopy 覆盖，非表值）"},
    {"page": "大树", "table": None, "reason": "W8 Ruling 25/注册表：树阶段名 canonical（treeStageCopy 覆盖，非表值）"},
    {"page": "幼苗", "table": None, "reason": "W8 Ruling 25/注册表：树阶段名 canonical（treeStageCopy 覆盖，非表值）"},
    {"page": "开花", "table": None, "reason": "W8 Ruling 25/注册表：树阶段名 canonical（treeStageCopy 覆盖，非表值）"},
    {"page": "种子", "table": None, "reason": "W8 Ruling 25/注册表：树阶段名 canonical（treeStageCopy 覆盖，非表值）"},
    {"page": "结果", "table": None, "reason": "W8 Ruling 25/注册表：树阶段名 canonical（treeStageCopy 覆盖，非表值）"},
    # ---- ach（22 条）----
    {"page": "三日不辍", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "专注大师", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "专注达人", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "举一反三", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "单日完成全部任务", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "启航", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "周冠军", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "复习达人", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "完成10次专注力训练", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "完成5次举一反三思考", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "掌握100道错题", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "掌握50道错题", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "百分学霸", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "百日积累", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "累计专注10小时", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "累计专注30小时", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "累计复习错题30次", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "累计打卡100次", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "训练达人", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "连续打卡3天", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "连续打卡7天", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    {"page": "首次完成打卡", "table": None, "reason": "W8 Ruling 25/注册表：成就定义 canonical（achievementCopy 覆盖，非表值）"},
    # 首页动画条：StreakBadge 把 emoji 与 `common.streakDays(days)` 的输出拼成一条，emoji 位塌成数值位后
    # 与表侧 `⟨$⟩天` 不同形；`⟨$⟩天` 本身由 SettingsStrings / ParentHomeStrings / ChildHabitChallengeStrings
    # 的同形模板配对，所以本组件只登记页面侧的组合串（不是漏译，天数文案已在表里）。
    {"page": "⟨$⟩ ⟨$⟩天", "table": None,
     "reason": "W8 Ruling 20 例外（同 W7 定值字面量一类）：Animations.kt:149 `$flameEmoji ${common.streakDays(days)}` "
               "把 emoji 与表侧天数词形拼成一条；表侧 `⟨$⟩天` 已由三张表配对，故只登记页面组合串"},
    # 报表页的评分/专注单位：表侧 `⟨$⟩分` 在 W8_REV 页面确有同形原文（WeekCompareRow `${thisFocus}分`），
    # 但 Task 7b 的 page 单边披露 `⟨$⟩分` 按值先把页面侧摘掉（L-19 遮蔽的又一实例），所以只能在表侧登记。
    {"page": None, "table": "⟨$⟩分",
     "reason": "W8：EfficiencyReportStrings.focusValue/scoreValue 的 `⟨$⟩分` 被 Task 7b 的 page 单边披露"
               "（`⟨$⟩分`，Pomodoro 单位槽）按值先摘自页面侧（L-19 遮蔽）；两语值由 W8CopyTest 钉住。"
               "W9 T3 复核后**仍按值摘**（不加 table_field）：该值由同一张表的 focusValue / scoreValue 两个"
               "同义槽持有，字段限定同样要拆成两条、而它们永远同进同出（同表同批次加的），拆条收益低于维护成本；"
               "风险面被限制在「这两条同义槽」（新写第三条同值仍会被本条按值吞掉），记在这里待后续波次"},
    # ---- 阶段 2 W9：日程通知兜底标题（**表侧单边**；取用点在 androidMain，闸门读不到）----
    # ScheduleAlarmStringsZh.alarmTitle 的「日程提醒」原文在迁移前只存在于
    # androidMain/platform/ScheduleAlarmReceiver.kt:14 的 `?: "日程提醒"`（组合期之外的平台回调），
    # 本脚本页面侧只读 commonMain、平台文件不登记（同 W6 周报正文四段的先例），所以只能在表侧披露。
    # 它不是新写文案：中文值与迁移前字面量逐字节相同（W9CopyTest.alarmTitlePinned 钉两语，
    # ChildScheduleCopyTest.scheduleAlarmCopyDiffers 钉 ZH≠EN）。
    {"page": None, "table": "日程提醒", "table_field": "ScheduleAlarmStrings.alarmTitle",
     "reason": "W9 T2：ScheduleAlarmStrings.alarmTitle 只在 androidMain/platform/ScheduleAlarmReceiver.kt"
               "（EXTRA_TITLE 缺失时的兜底通知标题）取词，闸门不读平台文件；ZH 值与迁移前字面量"
               "「日程提醒」逐字节相同，两语由 W9CopyTest.alarmTitlePinned 钉死。"
               "W9 T3（L-19）：表侧限定到 ScheduleAlarmStrings.alarmTitle——这是这条兜底标题在表里的"
               "唯一槽，限定后其他表再写出同值不会被这条披露吞掉"},
    # ---- v3.3 W1（Antigravity P0-01）：错题复习/举一反三 pending Snackbar 新写文案（表侧单边）----
    # 这四条不是"搬运"而是**新写**：规则 6/7 走统一审批 checkIn 后，Snackbar 改为
    # §五「+N 分待家长审核」形态（分值进实参位，镜像 TaskListStrings.checkInSuccessMessage）。
    # 迁移前页面没有这些整串（旧文案是静态整串 +3/+1 已提交形态），所以只能登记成表侧单边；
    # 两语整串由 MistakeCopyTest 的两组 InterpolatedCopyPins 钉死。旧四条静态字段
    # （gotItMessage / missedMessage / variationDoneMessage / reviewSuccessMessage）**保留不删**，
    # 仍与迁移前页面原文逐字节配对，不需要任何登记。
    {"page": None, "table": "🎉 做对了！+%s分待家长审核" % VALUE,
     "table_field": "MistakeDetailStrings.gotItPendingMessage",
     "reason": "v3.3 W1 P0-01 新写文案（§五 +N分待家长审核 形态）：MistakeDetailStringsZh.gotItPendingMessage，"
               "迁移前页面无此整串可比；两语由 MistakeCopyTest.mistakeDetailInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "💪 +%s分待家长审核，多复习几次就记住了" % VALUE,
     "table_field": "MistakeDetailStrings.missedPendingMessage",
     "reason": "v3.3 W1 P0-01 新写文案（同上）：MistakeDetailStringsZh.missedPendingMessage；钉死位置同上"},
    {"page": None, "table": "💡 举一反三完成 +%s分待家长审核" % VALUE,
     "table_field": "MistakeDetailStrings.variationPendingMessage",
     "reason": "v3.3 W1 P0-01 新写文案（规则 7 举一反三 +3 走审批）：MistakeDetailStringsZh.variationPendingMessage；钉死位置同上"},
    {"page": None, "table": "📖 复习完成！+%s分待家长审核 %s" % (VALUE, VALUE),
     "table_field": "MistakeListStrings.reviewPendingMessage",
     "reason": "v3.3 W1 P0-01 新写文案（快捷复习=间隔复习，规则 6 仅复习 +1）："
               "MistakeListStringsZh.reviewPendingMessage；两语由 "
               "MistakeCopyTest.mistakeListInterpolatedCopyPinsBothLanguages 钉死。"
               "旧 reviewSuccessMessage（表侧静态整串）与迁移前页面原文照常配对，不受本条影响"},
    # 快捷复习分值按规则 6 从「+3」（旧失控直提分值）改为「+1」，按钮徽标同步改词：
    # 表侧新值「复习+1」迁移前页面没有原文可比（表侧单边），页面旧值「复习+3」在
    # W1_REV 的 ChildMistakeListScreen 里确有原文、但表侧已不再持有（页面单边）。
    {"page": None, "table": "复习+1", "table_field": "MistakeListStrings.reviewButton",
     "reason": "v3.3 W1 P0-01：快捷复习按规则 6「仅复习 +1」发放待审积分，reviewButton 徽标随之改为「复习+1」；"
               "该值在迁移前页面不存在（旧值是「复习+3」，见下面那条页面单边登记）"},
    {"page": "复习+3", "table": None,
     "reason": "v3.3 W1 P0-01：W1_REV（4d28c8e）ChildMistakeListScreen 的快捷复习按钮原文「复习+3」——"
               "旧分值来自绕过 bizKey 的直提 submitApproval（指令 P0-01 点名的失控链路），"
               "现表侧 reviewButton 已改为「复习+1」，这条页面原文不再有表侧出处，按页面单边披露"},
    # ---- v3.3 W2（Antigravity P1-02 / P2-01 / 控制器折叠项 D）----
    # 错题详情页自评按钮徽标分值按规则 6 修正：(+5)/(+2) 是绕过审批的旧失控分值，
    # 现与 reviewMistake 实发分值一致改为 (+3)/(+1)。表侧新值与页面旧值各成单边，
    # 形态与上面「复习+1 / 复习+3」那一对完全同型（W2 折叠项 D）。
    {"page": None, "table": "✅ 做对了 (+3)", "table_field": "MistakeDetailStrings.gotItButton",
     "reason": "v3.3 W2 折叠项 D：规则 6 做对 +3（W1 P0-01 已接 checkIn，points=3），"
               "gotItButton 徽标随之改为「(+3)」；该值在迁移前页面不存在（旧值是「(+5)」，见下面页面单边登记）"},
    {"page": None, "table": "❌ 没记住 (+1)", "table_field": "MistakeDetailStrings.missedButton",
     "reason": "v3.3 W2 折叠项 D：规则 6 没记住按仅复习 +1（points=1），missedButton 徽标随之改为「(+1)」；"
               "该值在迁移前页面不存在（旧值是「(+2)」，见下面页面单边登记）"},
    {"page": "✅ 做对了 (+5)", "table": None,
     "reason": "v3.3 W2 折叠项 D：W1_REV（4d28c8e）ChildMistakeDetailScreen 自评按钮原文「✅ 做对了 (+5)」——"
               "(+5) 是绕过 bizKey 直提审批的失控分值残留，表侧已改为「(+3)」，按页面单边披露"},
    {"page": "❌ 没记住 (+2)", "table": None,
     "reason": "v3.3 W2 折叠项 D：同上，旧原文「❌ 没记住 (+2)」，表侧已改为「(+1)」，按页面单边披露"},
    # P1-02（指令【P1-02】/§四 状态机/§五 家长端历史口径）：历史卡分值语义 + 二级筛选新写文案。
    # 这些不是搬运而是**新写**：迁移前 ParentApprovalScreen 历史卡只有 `"+N"`（无汉字、不入集合）
    # 与逐态状态词（已按 W3 双边登记配对），所以全部登记表侧单边；两语由
    # ParentPointsCopyTest.parentApprovalCopyDiffers/…InterpolatedCopyPinsBothLanguages 钉死。
    {"page": None, "table": "0 (打卡已取消)", "table_field": "ParentApprovalStrings.scoreCancelled",
     "reason": "v3.3 W2 P1-02 新写文案：CANCELLED（未审批撤销，从未计分）的历史卡分值语义，§四 口径；"
               "迁移前页面无此整串（旧代码对所有非 APPROVED 一律红色 +N，正是指令点名的误导展示）"},
    {"page": None, "table": "0 (已拒绝)", "table_field": "ParentApprovalStrings.scoreRejected",
     "reason": "v3.3 W2 P1-02 新写文案：REJECTED（不计分）的历史卡分值语义；同上，迁移前页面无原文可比"},
    {"page": None, "table": "+%s (待审)" % VALUE, "table_field": "ParentApprovalStrings.scorePending",
     "reason": "v3.3 W2 P1-02 新写文案：PENDING（不计入余额、仅展示）的历史卡分值语义（函数型字段，"
               "分值进实参位）；正常历史列表不含 PENDING，穷举 when 分支展示用"},
    {"page": None, "table": "-%s (已扣回)" % VALUE, "table_field": "ParentApprovalStrings.scoreRevoked",
     "reason": "v3.3 W2 P1-02 新写文案：REVOKED（审批后撤销，REVERSAL 已扣回、净额 0）的历史卡分值语义；"
               "撤销扣回词面与 TaskListStrings.revertedClawedBackMessage 的「扣回 N 分」对齐"},
    {"page": None, "table": "撤销与取消", "table_field": "ParentApprovalStrings.historyFilterUndone",
     "reason": "v3.3 W2 P1-02 新写文案：历史二级筛选钮（覆盖 REVOKED+CANCELLED 两种孩子撤销终态）；"
               "「全部/已通过/已拒绝」复用 TaskListStrings.filterAll 与 statusApproved/statusRejected（已配对）。"
               "QA C6 修正：原值「已撤销」与 statusRevoked「已撤销（积分已扣回）」同族碰撞，改为「撤销与取消」"},
    # P2-01（指令【P2-01】/规则 16）：PointRecordType.PENALTY 的类型标签（两页各一槽，不同值）。
    {"page": None, "table": "未完成扣分", "table_field": "ChildPointsStrings.typePenalty",
     "reason": "v3.3 W2 P2-01 新写文案：孩子端积分明细页 PENALTY 类型标签（note 为空时回退显示）；"
               "迁移前页面没有 PENALTY 分支（旧扣分走 ADJUSTMENT），无页面原文可比"},
    {"page": None, "table": "⚠️ 未完成扣分", "table_field": "ParentPointsStrings.typePenalty",
     "reason": "v3.3 W2 P2-01 新写文案：家长端积分记录卡 PENALTY 类型标签（本表 type* 槽带 emoji 前缀的既有风格）；"
               "与孩子端 ChildPointsStrings.typePenalty 是**两个值**（差 ⚠️ 前缀），沿两表 type* 不跨表复用先例"},
    # ---- v3.3 W3（M3 界面重设计 指令 §3.3.1/§3.3.2）：孩子首页/任务打卡页新写文案（表侧单边）----
    # 这四条是重设计的**新写**词面，迁移前页面无对应原文可比；两语由 StringsCopyTest 的
    # childHomeCopyDiffers / childHomeInterpolatedCopyPinsBothLanguages / taskListInterpolatedCopyPinsBothLanguages
    # / taskListEnglishPluralsCoverOneAndOther 逐字钉死（视觉重设计不动任何旧配对字段）。
    {"page": None, "table": "⏳ %s 个打卡正在等家长盖章 (+%s分)" % (VALUE, VALUE),
     "table_field": "ChildHomeStrings.pendingApprovalCapsule",
     "reason": "v3.3 W3 §3.3.1-3 新写文案：待审进度胶囊（AssistChip 形态，Hero 正下方）。详情展开仍渲染"
               "pendingApprovalSummary + approved/rejected 行（均已与迁移前原文配对，信息不删减）；"
               "胶囊整串在迁移前页面不存在，两语由 childHomeInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "🎯 今日必做", "table_field": "ChildHomeStrings.ctaTodayMustDoTitle",
     "reason": "v3.3 W3 §3.3.1-5 新写文案：CTA 快捷行动卡「今日必做」标题（副标题复用 entryStartCheckinSubtitle、"
               "导航目标 Screen.ChildTaskList 与 4 步引导既有入口一致，不删任何导航点）；ZH≠EN 由 childHomeCopyDiffers 钉死"},
    {"page": None, "table": "🍅 开始专注", "table_field": "ChildHomeStrings.ctaStartFocusTitle",
     "reason": "v3.3 W3 §3.3.1-5 新写文案：CTA 快捷行动卡「开始专注」标题（副标题复用 entryPomodoroSubtitle，"
               "导航目标 Screen.ChildPomodoro 同上）；ZH≠EN 由 childHomeCopyDiffers 钉死"},
    {"page": None, "table": "打卡预得 +%s分（需审批）" % VALUE,
     "table_field": "TaskListStrings.expectedPointsLabel",
     "reason": "v3.3 W3 §3.3.2-3 新写文案：任务卡内预得分值（指令要求「打卡预得 +N 分（需审批）」，避免误读为立即加分）。"
               "旧 pointsEarnedLabel（`+⟨$⟩分`）**保留不删**——它仍与 Task9 迁移前 ChildHomeScreen 的 `+N分` 原文配对，"
               "首页布置任务卡继续用；本条两语+英文单复数由 taskListInterpolatedCopyPinsBothLanguages / "
               "taskListEnglishPluralsCoverOneAndOther 钉死"},
    # ---- v3.3 W4（家长端 M3 重设计 指令 §3.3.3/§3.3.4/§3.3.5）：审批看板/积分账本/家长驾驶舱新写文案 ----
    # 以下 28 条都是重设计的**新写**词面（迁移前页面无对应原文），两语由
    # ParentPointsCopyTest（parentApprovalCopyDiffers / parentApprovalInterpolatedCopyPinsBothLanguages /
    # crossTableVocabularyPinned）、ChildRewardStoreCopyTest（childPointsCopyDiffers /
    # childPointsInterpolatedCopyPinsBothLanguages）、StringsCopyTest（parentHomeCopyDiffers /
    # parentHomeInterpolatedCopyPinsBothLanguages）逐字钉死；旧配对字段一律保留不动。
    {"page": None, "table": "每日任务", "table_field": "ParentApprovalStrings.typeChipTask",
     "reason": "v3.3 W4 §3.3.3-2 新写文案：ApprovalCard 头部业务类型 SuggestionChip（actionType=TASK_COMPLETE）。"
               "八条 typeChip* 两两互不相同（中文/英文 distinct=8 由 parentApprovalCopyDiffers 断言）"},
    {"page": None, "table": "习惯打卡", "table_field": "ParentApprovalStrings.typeChipHabit",
     "reason": "v3.3 W4 §3.3.3-2 新写文案：HABIT_CHECKIN 业务 chip。刻意与 ChildHomeStrings.entryHabitChallengeTitle"
               "「习惯挑战」**不同值**（不重开同值槽），词面对准提交侧 actionType=HABIT_CHECKIN 的打卡语义"},
    {"page": None, "table": "家长布置", "table_field": "ParentApprovalStrings.typeChipAssignment",
     "reason": "v3.3 W4 §3.3.3-2 新写文案：ASSIGNMENT 业务 chip"},
    {"page": None, "table": "每日目标", "table_field": "ParentApprovalStrings.typeChipTarget",
     "reason": "v3.3 W4 §3.3.3-2 新写文案：DAILY_TARGET 业务 chip"},
    {"page": None, "table": "错题复习", "table_field": "ParentApprovalStrings.typeChipMistake",
     "reason": "v3.3 W4 §3.3.3-2 新写文案：MISTAKE_REVIEW 业务 chip"},
    {"page": None, "table": "专注番茄钟", "table_field": "ParentApprovalStrings.typeChipFocus",
     "reason": "v3.3 W4 §3.3.3-2 新写文案：FOCUS_COMPLETE 业务 chip"},
    {"page": None, "table": "一题多解", "table_field": "ParentApprovalStrings.typeChipVariation",
     "reason": "v3.3 W4 §3.3.3-2 新写文案：VARIATION 业务 chip"},
    {"page": None, "table": "学习打卡", "table_field": "ParentApprovalStrings.typeChipOther",
     "reason": "v3.3 W4 §3.3.3-2 新写文案：未知 actionType 的兜底业务 chip（when else 支）"},
    {"page": None, "table": "待审总笔数：%s 笔" % VALUE, "table_field": "ParentApprovalStrings.pendingCountLabel",
     "reason": "v3.3 W4 §3.3.3-1 新写文案：Tab 下方待审资产看板「待审总笔数」行，N 直接来自 pendingApprovals.size"
               "（既有 getAllApprovals 流，不新增查询）；两语由 parentApprovalInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "待发放总积分：+%s 分" % VALUE, "table_field": "ParentApprovalStrings.pendingPointsLabel",
     "reason": "v3.3 W4 §3.3.3-1 新写文案：看板「待发放总积分」行，M=sumOf requestedPoints（同上，不新增查询）"},
    {"page": None, "table": "全部通过 (+%s分)" % VALUE, "table_field": "ParentApprovalStrings.approveAllPointsButton",
     "reason": "v3.3 W4 §3.3.3-1 新写文案：看板批量钮（指令词面「全部通过 (+M分)」）。旧 approveAllButton「全部通过」"
               "**保留不删**——它仍与迁移前顶栏原文配对，并继续做对话框标题；埋点 APPROVAL_ACTION 三调用点计数不变"},
    {"page": None, "table": "完成任务：%s" % VALUE, "table_field": "ParentApprovalStrings.taskCompleteDescription",
     "reason": "v3.3.6 审批描述本地化：审批卡「完成任务：<标题>」显示模板（DB 存 canonical 中文，渲染时模板 + "
               "localizedPresetText 标题取词）；两语由 ParentPointsCopyTest.parentApprovalInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "错题复习：%s" % VALUE, "table_field": "ParentApprovalStrings.mistakeReviewDescription",
     "reason": "v3.3.6 审批描述前缀本地化：审批卡「错题复习：<note>」显示模板（DB 存 canonical 中文，"
               "渲染时模板 + localizedPresetText 取词）；两语由 ParentPointsCopyTest.parentApprovalInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "举一反三思考: %s" % VALUE, "table_field": "ParentApprovalStrings.variationDescription",
     "reason": "v3.3.6 审批描述前缀本地化：审批卡「举一反三思考: <标题>」显示模板（同上，DB 原文为半角冒号+空格）；"
               "两语由 ParentPointsCopyTest.parentApprovalInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "完成每日目标：%s" % VALUE, "table_field": "ParentApprovalStrings.dailyTargetDescription",
     "reason": "v3.3.6 审批描述前缀本地化：审批卡「完成每日目标：<标题>」显示模板；"
               "两语由 ParentPointsCopyTest.parentApprovalInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "每日学习目标全部达成奖励", "table_field": "ParentApprovalStrings.dailyTargetAllDoneDescription",
     "reason": "v3.3.6 审批描述前缀本地化：审批卡「每日学习目标全部达成奖励」整句模板（无实参位）；"
               "两语由 ParentPointsCopyTest.parentApprovalInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "习惯打卡: %s" % VALUE, "table_field": "ParentApprovalStrings.habitCheckInDescription",
     "reason": "v3.3.6 审批描述前缀本地化：审批卡「习惯打卡: <标题>」显示模板（DB 原文为半角冒号+空格）；"
               "两语由 ParentPointsCopyTest.parentApprovalInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "完成布置任务: %s" % VALUE, "table_field": "ParentApprovalStrings.assignmentDescription",
     "reason": "v3.3.6 审批描述前缀本地化：审批卡「完成布置任务: <任务名>」显示模板（DB canon 由 "
               "CanonicalChildHomeText.assignmentDescription 写入，storage boundary 值不进表）；"
               "两语由 ParentPointsCopyTest.parentApprovalInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "确认一次通过全部 %s 笔申请，共发放 +%s 分？" % (VALUE, VALUE),
     "table_field": "ParentApprovalStrings.approveAllDialogMessage",
     "reason": "v3.3 W4 §3.3.3-1 新写文案：批量确认对话框正文（两个实参进位，沿 W1 双值登记写法）；"
               "确认/取消钮复用 CommonStrings.confirmButton/cancelButton（双边已配对）"},
    {"page": None, "table": "当前可用积分", "table_field": "ChildPointsStrings.balanceSubtitle",
     "reason": "v3.3 W4 §3.3.4-1 新写文案：资产看板余额副标。与 ChildWishGoalStrings 长串「当前可用积分：…」是两个值"
               "（整串不同形，不构成遮蔽）；家长端 ParentPointsScreen 跨表消费本槽（同一中文值一个英文出处）"},
    {"page": None, "table": "🌟 累计获得 %s 分" % VALUE, "table_field": "ChildPointsStrings.totalEarnedValue",
     "reason": "v3.3 W4 §3.3.4-1 新写文案：🌟 累计获得行（账本正分合计，只读展示不参与余额判等）；"
               "EN 取 Total 词形（Ruling 44「累计 = Total」）；两语由 childPointsInterpolatedCopyPinsBothLanguages 钉死"},
    {"page": None, "table": "昨天", "table_field": "ChildPointsStrings.sectionYesterday",
     "reason": "v3.3 W4 §3.3.4-2 新写文案：时间轴分组标题（两页共用，ParentPointsScreen 跨表消费）"},
    {"page": None, "table": "本周更早", "table_field": "ChildPointsStrings.sectionWeekEarlier",
     "reason": "v3.3 W4 §3.3.4-2 新写文案：时间轴分组标题（近 7 天滚动窗，与 pointRecordSection 分桶口径一致）"},
    {"page": None, "table": "🕰️ 历史记录", "table_field": "ChildPointsStrings.sectionHistory",
     "reason": "v3.3 W4 §3.3.4-2 新写文案：时间轴分组标题。带 🕰️ 前缀与 ParentApprovalStrings.historyTab「历史记录」"
               "刻意做成**两个值**（不重开同值槽，沿 typePenalty 差前缀先例）；行首 emoji 两表一致（Ruling 17）。"
               "同组 sectionToday=「今天」不登记——该值已由 MistakeListStrings.forecastLabels 首元素在表侧集合内"
               "（集合相等比较不重开槽），同值同译由 crossTableVocabularyPinned 钉死"},
    {"page": None, "table": "打卡撤销", "table_field": "ChildPointsStrings.tagCheckInUndo",
     "reason": "v3.3 W4 §3.3.4-3 新写文案：REVERSAL 条目 [打卡撤销] 小标签词面（方括号为页面装饰不入表）；"
               "PENALTY 的 [未完成扣分] 沿用 W2 typePenalty 不新建；家长端 PointRecordCard 跨表消费本槽"},
    {"page": None, "table": "🔔 待办提醒", "table_field": "ParentHomeStrings.urgentBarTitle",
     "reason": "v3.3 W4 §3.3.5-1 新写文案：第 1 层紧急待办横幅标题（counts 走本页既有 getPendingCount/"
               "getPendingProofCount 流）；行首 emoji 两表一致（Ruling 17）"},
    {"page": None, "table": "立即处理", "table_field": "ParentHomeStrings.urgentProcessButton",
     "reason": "v3.3 W4 §3.3.5-1 新写文案：横幅「立即处理」钮（直达 Screen.ParentApproval 既有路由）"},
    {"page": None, "table": "%s 条积分申请待批" % VALUE, "table_field": "ParentHomeStrings.urgentTodoApprovals",
     "reason": "v3.3 W4 §3.3.5-1 新写文案：仅积分待审时的横幅正文；两语+单复数由 parentHome pin 测试钉死"},
    {"page": None, "table": "%s 张证明待审" % VALUE, "table_field": "ParentHomeStrings.urgentTodoProofs",
     "reason": "v3.3 W4 §3.3.5-1 新写文案：仅证明待审时的横幅正文"},
    {"page": None, "table": "%s 条积分申请待批，%s 张证明待审" % (VALUE, VALUE),
     "table_field": "ParentHomeStrings.urgentTodoBoth",
     "reason": "v3.3 W4 §3.3.5-1 新写文案：两类待办同屏时的合并正文（指令原句；两个实参进位）"},
    {"page": None, "table": "专注时长", "table_field": "ParentHomeStrings.overviewFocusDuration",
     "reason": "v3.3 W4 §3.3.5-2 新写文案：Daily Pulse 宫格「专注时长」指标标签（数值模板跨表复用 "
               "ParentDashboardStrings.focusMinutesValue + common.minuteLabel，均已双边配对，本页不重开分钟槽）"},
    {"page": None, "table": "待复习错题", "table_field": "ParentHomeStrings.overviewMistakesDue",
     "reason": "v3.3 W4 §3.3.5-2 新写文案：Daily Pulse 宫格「待复习错题」指标标签（计数为 allMistakes × "
               "SpacedRepetition.isDueForReview 内存过滤，与 ChildHome 同源，不新增查询）"},
    {"page": None, "table": "日常任务与激励", "table_field": "ParentHomeStrings.groupDailyTitle",
     "reason": "v3.3 W4 §3.3.5-3 新写文案：第 3 层分组标题 1（2x2 网格：任务管理/布置任务/积分管理/奖励商店）"},
    {"page": None, "table": "学情追踪与辅导", "table_field": "ParentHomeStrings.groupStudyTitle",
     "reason": "v3.3 W4 §3.3.5-3 新写文案：第 3 层分组标题 2（2x2 网格：错题分析/成长报告/辅导建议/每日日程）"},
    {"page": None, "table": "高级与设置", "table_field": "ParentHomeStrings.groupAdvancedTitle",
     "reason": "v3.3 W4 §3.3.5-3 新写文案：第 3 层横向快捷条标题（完成证明/积分审核/心愿目标/任务模板/数据大屏/周报/设置，"
               "旧 15 卡导航目标 1:1 全保留）"},
    # ---- v3.3 W5（其余 13 页 M3 统一升级 指令 §3.4）：商店消耗钮/趋势图例/待审预估副标新写文案 ----
    # 以下 4 条都是重设计的新写词面（迁移前页面无对应原文），两语由 ChildRewardStoreCopyTest（redeemSpendButton）/
    # StringsCopyTest.parentDashboardCopyDiffers（trend*Legend）/ WishCopyTest（balanceSubPending）逐字钉死；
    # 旧配对字段一律保留不动。
    {"page": None, "table": "消耗 %s 积分" % VALUE, "table_field": "ChildRewardStoreStrings.redeemSpendButton",
     "reason": "v3.3 W5 §3.4-奖励1 新写文案：兑换网格卡钮显式成本提示「消耗 N 积分」（指令词面，原钮只有「兑换」）。"
               "旧 redeemButton「兑换」**保留不删**——仍与迁移前 :304 按钮原文配对；EN 单复数由 pin 测试钉死"},
    {"page": None, "table": "已结算", "table_field": "ParentDashboardStrings.trendSettledLegend",
     "reason": "v3.3 W5 §3.4-报表2 新写文案：7 日趋势图实线图例（已入账记录流，与待审预估虚线分离）。"
               "两语由 parentDashboardCopyDiffers 断言互异并逐字钉死"},
    {"page": None, "table": "待审预估", "table_field": "ParentDashboardStrings.trendPendingLegend",
     "reason": "v3.3 W5 §3.4-报表2 新写文案：7 日趋势图虚线图例（PENDING 审批单按 date 聚合 requestedPoints，"
               "只读展示流，与 ParentApprovalScreen 同源查询，不新增写路径）"},
    {"page": None, "table": "当前余额 %s 分 · 另有 %s 分待家长确认" % (VALUE, VALUE),
     "table_field": "GrowthReportStrings.balanceSubPending",
     "reason": "v3.3 W5 §3.4-报表2 新写文案：成长报告 🌟 行在有待审积分时的余额副标（已结算 vs 待审区分；"
               "无待审时继续走旧 balanceSub，两语由 growthReportInterpolatedCopyPinsBothLanguages 钉死；"
               "分享文本 reportText 不含该行，保持迁移前逐字节形态）"},
    # ---- 终审修复（I-1，指令 §3.3.2-4）：任务卡撤销二度确认对话框新写文案（表侧单边）----
    {"page": None, "table": "确定要撤销「%s」的打卡吗？已发放的积分会被扣回。" % VALUE,
     "table_field": "TaskListStrings.revertConfirmMessage",
     "reason": "终审 I-1 §3.3.2-4 新写文案：显式撤销钮的二度确认对话框正文（迁移前页面无此对话框、无原文可比）。"
               "标题复用 undoButton、按钮复用 CommonStrings.confirmButton/cancelButton（均已双边登记，不重开同值槽）；"
               "字段命名走 revert… 前缀避开存储边界闸门 undo… sink 词根（W9 T1 先例）；"
               "两语由 StringsCopyTest.taskListInterpolatedCopyPinsBothLanguages 逐字钉死"},
    # ---- v3.3.1 D-08（指令 §3.3 / P0-03）：心愿账本修复的新写文案（表侧单边 7 条）----
    # 这批全是"账本 note 不再存文案 → 文案改由明细页派生"与"删除要如实承诺退还"新写出来的词面，
    # 迁移前页面里没有对应原文（旧形态是硬编码中文直写 DB，本来就不在文案表里，见
    # docs/antigravity-v331-directives.md §3.3 工程师复核补充 2）。两语由
    # ChildRewardStoreCopyTest.childPoints* 与 WishCopyTest.parentWishGoal* 逐字钉死。
    {"page": None, "table": "存入心愿「%s」" % VALUE,
     "table_field": "ChildPointsStrings.wishDeposit",
     "reason": "v3.3.1 D-08-4 新写文案：明细页按 note 业务键 `wish_deposit:<goalId>` 派生的条目行，"
               "实位是回查 wish_goals 后包 localizedPresetText 的心愿显示名"
               "（ChildPointsScreen / ParentPointsScreen / ParentDashboardScreen 三个消费面共用本槽）"},
    {"page": None, "table": "心愿退回「%s」" % VALUE,
     "table_field": "ChildPointsStrings.wishRefund",
     "reason": "v3.3.1 D-08-4 新写文案：`wish_refund:<goalId>` 正向退款流水的条目行（同上门派生）"},
    {"page": None, "table": "存入心愿",
     "table_field": "ChildPointsStrings.wishDepositGeneric",
     "reason": "v3.3.1 D-08-4 新写文案：心愿已删除、回查不到名字时的通用兜底行"
               "（append-only 账本只留 id，退款流水必然查不到已删除心愿，故需要这一条）"},
    {"page": None, "table": "心愿退回",
     "table_field": "ChildPointsStrings.wishRefundGeneric",
     "reason": "v3.3.1 D-08-4 新写文案：退款流水的通用兜底行（同上）"},
    {"page": None, "table": "删除心愿",
     "table_field": "ParentWishGoalStrings.removeDialogTitle",
     "reason": "v3.3.1 D-08-3 新写文案：家长端删除确认弹窗标题（旧实现点一下裸删、没有弹窗，"
               "故迁移前页面无此原文）。字段名走 remove… 前缀避开存储边界闸门 delete… sink 词根"
               "（沿 ParentWishGoalStrings.removedMessage 先例）；确认/取消钮复用 "
               "CommonStrings.confirmButton/cancelButton（均已双边登记，不重开同值槽）"},
    {"page": None, "table": "确定删除「%s」吗？" % VALUE,
     "table_field": "ParentWishGoalStrings.removeConfirmMessage",
     "reason": "v3.3.1 D-08-3 新写文案：删除确认正文，实位是本地化后的心愿显示名"},
    {"page": None, "table": "该心愿已存入 %s 积分，删除后将自动退还至孩子积分余额。" % VALUE,
     "table_field": "ParentWishGoalStrings.removeRefundNotice",
     "reason": "v3.3.1 D-08-3 新写文案：退还承诺行（只在 isActive && savedPoints>0 时渲染，"
               "与 WishGoalRepository.deleteGoal 的退款条件同源）；英文单复数走 pointsWord，"
               "两语由 WishCopyTest.parentWishGoalInterpolatedCopyPinsBothLanguages 钉死"},
    # ---- v3.3.1 D-03（任务卡动态审批态 指令 §4.1 P1-01）：已打卡卡状态小标 + 重新打卡引导（表侧单边 6 条）----
    # 这批是 D-03 修复的**新写**词面：迁移前页面（TASK8_REV 2304fa7）只有静态"打卡成功/N分"原文，
    # 审批态小标与引导钮在本缺陷修复前根本不存在（旧卡拒绝后外观不变，正是指令点名要修的形态）。
    # 词面同源 ParentApprovalScreen 历史标签（status* 槽各自已双边登记；本表槽都带 emoji/括号差值，
    # 与之**不同串**、不构成遮蔽）。两语由 StringsCopyTest.taskListInterpolatedCopyPinsBothLanguages /
    # taskListEnglishPluralsCoverOneAndOther / taskListCopyDiffers 逐字钉死。
    {"page": None, "table": "⏳ 待家长审核 (+%s分)" % VALUE, "table_field": "TaskListStrings.approvalPendingBadge",
     "reason": "v3.3.1 D-03 指令 §4.1-2 新写文案：已打卡卡当日 bizKey 最新态 PENDING 小标（指令词面"
               "「⏳ 待家长审核 (+{0}分)」，分值进实参位）；两语钉死见本节头注释"},
    {"page": None, "table": "✅ 积分已到账 (+%s分)" % VALUE, "table_field": "TaskListStrings.approvalApprovedBadge",
     "reason": "v3.3.1 D-03 指令 §4.1-2 新写文案：APPROVED 小标（「✅ 积分已到账 (+{0}分)」）；同上"},
    {"page": None, "table": "⛔ 家长已拒绝 (未计分)", "table_field": "TaskListStrings.approvalRejectedBadge",
     "reason": "v3.3.1 D-03 指令 §4.1-2 新写文案：REJECTED 小标（不计分，分值不进句子）。与 "
               "ParentApprovalStrings.statusRejected「已拒绝」同源口径、不同串，不重开同值槽"},
    {"page": None, "table": "↩️ 打卡已取消", "table_field": "TaskListStrings.approvalCancelledBadge",
     "reason": "v3.3.1 D-03 新写文案：CANCELLED 小标（指令词面「↩️ 打卡已取消」，图标口径同 "
               "ParentApprovalScreen.kt statusIcon 的 CANCELLED「↩️」）。与 statusCancelled"
               "「已取消打卡（未计分）」、scoreCancelled「0 (打卡已取消)」均为不同串"},
    {"page": None, "table": "🔄 已撤销（积分已扣回）", "table_field": "TaskListStrings.approvalRevokedBadge",
     "reason": "v3.3.1 D-03 新写文案：REVOKED 小标。brief 要求 CANCELLED 与 REVOKED **词面分开**，"
               "词面逐字节取 ParentApprovalStrings.statusRevoked 加 🔄 图标前缀（图标口径同该页 "
               "statusIcon 的 REVOKED「🔄」），与不带前缀的原槽是两个值、不构成遮蔽"},
    {"page": None, "table": "重新打卡", "table_field": "TaskListStrings.recheckInButton",
     "reason": "v3.3.1 D-03 指令 §4.1-2 新写文案：REJECTED 态「重新打卡」引导钮（checkInForTask 对 "
               "REJECTED 天然新建 PENDING，本槽只是把该路径做成可见入口）；整枝表组内该中文值唯一持有者"},
    {"page": None, "table": "未打卡(点击打卡)", "table_field": "TaskListStrings.notCheckedInContentDescription",
     "reason": "v3.3.6 P1-10 #8 新写文案：今日打卡屏 56dp 打卡钮在未打卡态的读屏描述（未打卡态点击节点原先"
               "只有 emoji 文本、无描述），与 completedContentDescription「已完成(点击撤销)」对称；"
               "两语由 StringsCopyTest.taskListCopyDiffers 钉死"},
    # ---- v3.3.1 D-10（家长撤回审批闭环 指令 §4.4）：历史 APPROVED 卡撤回钮/弹窗/snackbar 新写文案（表侧单边 5 条）----
    # 这批是 D-10 修复的**新写**词面：迁移前页面（W3_REV aae364e 与现工作区）历史卡只读、没有撤回
    # 控件，所以五条都没有页面原文可比。静态三条由 ParentPointsCopyTest.parentApprovalCopyDiffers
    # 断言 ZH≠EN，函数两条由 parentApprovalInterpolatedCopyPinsBothLanguages 逐字双语钉死（含 EN 单复数）。
    # 字段命名统一 revoke… 前缀：undo… 是存储边界闸门 sink 词根（沿 W9 T1 revert… 避让先例）。
    {"page": None, "table": "撤回通过", "table_field": "ParentApprovalStrings.revokeApprovalButton",
     "reason": "v3.3.1 D-10 指令 §4.4-1 新写文案：历史 APPROVED 卡「撤回通过」钮面（终态卡与空 bizKey "
               "遗留行不渲染本钮）。与 statusRevoked「已撤销（积分已扣回）」、historyFilterUndone"
               "「撤销与取消」都是不同串，不构成遮蔽"},
    {"page": None, "table": "确认撤回审批？", "table_field": "ParentApprovalStrings.revokeConfirmTitle",
     "reason": "v3.3.1 D-10 指令 §4.4-1 新写文案：撤回二次确认对话框标题（确认/取消钮复用 "
               "CommonStrings.confirmButton/cancelButton，均已双边登记，不重开同值槽）"},
    {"page": None, "table": "该申请已是终态（可能已被孩子端撤销），未扣回积分",
     "table_field": "ParentApprovalStrings.revokeTerminalMessage",
     "reason": "v3.3.1 D-10 新写文案：撤回入口点击后仓库层返回 0（终态/空 bizKey 幂等拒绝）时的"
               "如实 snackbar（brief 要求「已被孩子端撤销则提示已终态」）"},
    {"page": None, "table": "撤回后将扣回已发放的 %s 积分，并将申请状态置为已撤销。" % VALUE,
     "table_field": "ParentApprovalStrings.revokeConfirmMessage",
     "reason": "v3.3.1 D-10 指令 §4.4-1 新写文案：确认对话框正文（指令整句词面，扣回分值进实参位）；"
               "「扣回」口径与 scoreRevoked「-⟨$⟩ (已扣回)」同族、整串不同形"},
    {"page": None, "table": "🔄 已撤回审批，扣回 %s 分" % VALUE,
     "table_field": "ParentApprovalStrings.revokeSuccessMessage",
     "reason": "v3.3.1 D-10 新写文案：撤回成功 snackbar（🔄 与历史卡 REVOKED statusIcon 图标口径一致，"
               "emoji 不受 i18n 约束 RA8；EN 单复数走 pointsWord，两语由 pin 测试钉死）"},
    # ---- v3.3.1 D-11（超期待审一键清理 指令 §5.2）：看板下方提示条/清理钮/二次确认/snackbar 新写文案（表侧单边 5 条）----
    # 这批是 D-11 修复的**新写**词面：修复前待审看板只有批量通过钮、没有超期清理控件，五条均无页面原文可比。
    # 静态两条（钮面/弹窗标题）由 parentApprovalCopyDiffers 断言 ZH≠EN；函数三条由
    # parentApprovalInterpolatedCopyPinsBothLanguages 逐字双语钉死（EN 单复数手写分支，沿 pendingCountLabel 先例）。
    {"page": None, "table": "%s 笔申请已超过 30 天未审核" % VALUE,
     "table_field": "ParentApprovalStrings.stalePendingNote",
     "reason": "v3.3.1 D-11 指令 §5.2-2 新写文案：超期待审提示条读数行（仅 stalePendingCount>0 渲染；"
               "30 天口径出自 PointRepository.STALE_PENDING_MILLIS，量词 笔 与 pendingCountLabel 同族）"},
    {"page": None, "table": "清理超期申请", "table_field": "ParentApprovalStrings.staleCleanButton",
     "reason": "v3.3.1 D-11 指令 §5.2-2 新写文案：提示条上的清理钮面（触发二次确认，不直接写库）"},
    {"page": None, "table": "确认清理超期申请？", "table_field": "ParentApprovalStrings.staleConfirmTitle",
     "reason": "v3.3.1 D-11 新写文案：清理二次确认对话框标题（确认/取消钮复用 CommonStrings.confirmButton/"
               "cancelButton，均已双边登记，不重开同值槽）"},
    {"page": None, "table": "将把 %s 笔超过 30 天仍未审核的申请置为已取消。这些申请从未发放积分，取消后余额不变；实际笔数以执行时为准。" % VALUE,
     "table_field": "ParentApprovalStrings.staleConfirmMessage",
     "reason": "v3.3.1 D-11 新写文案：确认对话框正文（笔数进实参位；如实承诺「从未发放积分/余额不变」，"
               "与仓库层 undoCheckIn PENDING 半区零扣回语义一致）。终审 Minor-4 词面追加「实际笔数以"
               "执行时为准」——提示条读数出自组合期 threshold 快照，长驻页面偏旧时以仓库层执行时重筛"
               "为准（清理路径现状即正确，最小方案只披露不重构），钉死串同步更新"},
    {"page": None, "table": "🧹 已清理 %s 笔超期申请" % VALUE,
     "table_field": "ParentApprovalStrings.staleCleanedMessage",
     "reason": "v3.3.1 D-11 新写文案：清理结果 snackbar（按实际清理笔数如实反馈，二次清理竞态报 0；"
               "🧹 emoji 不受 i18n 约束 RA8）"},
    # ---- v3.3.1 终审修复批 Minor-3（REJECTED 撤销词面）：表侧单边 1 条 ----
    # 修复前 REJECTED 单撤销与 PENDING 共用「尚未审批，无积分变动」文案；新槽为本批新写，
    # 迁移前页面无原文可比。两语由 StringsCopyTest.taskListInterpolatedCopyPinsBothLanguages
    # 逐字钉死；命名沿用 revert… 前缀避让存储边界闸门 undo… sink 词根（W9 T1 先例）。
    {"page": None, "table": "↩️ 已撤销 %s（该申请已被拒绝，撤销不产生积分变动）" % VALUE,
     "table_field": "TaskListStrings.revertedRejectedMessage",
     "reason": "终审 Minor-3 新写文案：REJECTED 态撤销专用 snackbar（ChildTaskListScreen 按渲染点"
               "当日审批态分流；撤销只清完成记录、零积分变动，与 undoCheckIn REJECTED 半区语义一致）"},
]


def read(rev, rel):
    """rev == WORKTREE 时读工作区文件，否则读 `git show rev:rel`。"""
    path = SRC_ROOT + rel
    if rev == WORKTREE:
        return io.open(path, encoding="utf-8").read()
    proc = subprocess.run(["git", "show", "%s:%s" % (rev, path)], capture_output=True)
    if proc.returncode:
        sys.exit("!! git show %s:%s 失败：%s" % (rev, path, proc.stderr.decode("utf-8", "replace")))
    return proc.stdout.decode("utf-8")


def literals(src):
    """返回 [(offset, 字面量文本)]，字面量文本里的插值整体塌成 VALUE，注释被跳过。"""
    out = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if c == "/" and src[i + 1:i + 2] == "/":
            j = src.find("\n", i)
            i = n if j < 0 else j
            continue
        if c == "/" and src[i + 1:i + 2] == "*":
            depth = 1
            i += 2
            while i < n and depth:
                if src[i:i + 2] == "/*":
                    depth += 1
                    i += 2
                elif src[i:i + 2] == "*/":
                    depth -= 1
                    i += 2
                else:
                    i += 1
            continue
        if c == '"':
            text, nxt = scan_string(src, i)
            out.append((i, text))
            i = nxt
            continue
        i += 1
    return out


def scan_string(src, i):
    """src[i] == '"'；返回 (塌掉插值后的内容, 闭引号之后的下标)。"""
    i += 1
    out = []
    n = len(src)
    while i < n:
        c = src[i]
        if c == "\\":
            out.append(src[i:i + 2])
            i += 2
            continue
        if c == '"':
            return "".join(out), i + 1
        if c == "$" and src[i + 1:i + 2] == "{":
            _, i = scan_interp(src, i + 1)
            out.append(VALUE)
            continue
        if c == "$" and src[i + 1:i + 2] and (src[i + 1].isalnum() or src[i + 1] == "_"):
            i += 1
            while i < n and (src[i].isalnum() or src[i] == "_"):
                i += 1
            out.append(VALUE)
            continue
        out.append(c)
        i += 1
    return "".join(out), i


def scan_interp(src, i):
    """src[i] == '{'（即 `${` 的那个花括号）；返回 (内容, 匹配闭花括号之后的下标)。"""
    depth = 0
    out = []
    n = len(src)
    while i < n:
        c = src[i]
        if c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
            if depth == 0:
                return "".join(out), i + 1
        elif c == '"':
            inner, i = scan_string(src, i)
            out.append(inner)
            continue
        out.append(c)
        i += 1
    return "".join(out), i


def page_templates(page_specs):
    """页面侧：所有塌掉插值后仍含汉字的字面量 -> {模板: [(文件, 行, 原文是否数字格式串)]}。"""
    found = {}
    for rev, rel in page_specs:
        src = read(rev, rel)
        for offset, text in literals(src):
            if not CJK.search(text):
                continue
            lineno = src.count("\n", 0, offset) + 1
            # 以数字格式串开头的字面量 = 单位被写在格式串"里面"，正是 Ruling 20 拆分位点的形状
            found.setdefault(text, []).append((rel, lineno, bool(FORMAT_SPEC.match(text))))
    return found


def parse_page_spec(spec, default_rev):
    """`--page` 支持 `REV:路径` 与裸路径；裸路径需要 `--pages-rev`（页面必须取迁移前的原文）。"""
    head, sep, tail = spec.partition(":")
    if sep and "/" not in head and "\\" not in head:
        return (head, tail)
    if not default_rev:
        sys.exit("!! --page %r 没有带 rev，而 --pages-rev 也没给。"
                 "页面侧必须是**迁移前**的原文（`--pages-rev <rev>` 或写成 `<rev>:%s`），"
                 "拿工作区的已迁页面来比会把整张表报成 invented。" % (spec, spec))
    return (default_rev, spec)


def _norm_field(field_id):
    """把表侧字段 id 归一成「表名.字段名」（去掉 `Zh` 语言段标记）。

    [table_templates] 收集出来的 id 形如 `CommonStringsZh.cancelButton`（带表变量的 marker），
    而登记的 `table_field` 按可读写法记**表名**（`CommonStrings.cancelButton`，L-19 的收口形状）。
    两边都归一化再比，于是两种写法都认；`--table <path>#<任意 marker>` 传进来的 marker 也照旧匹配
    （不以 `Zh` 结尾就原样返回）。
    """
    table_name, dot, name = field_id.rpartition(".")
    if not dot:
        return field_id
    if table_name.endswith("Zh"):
        table_name = table_name[:-2]
    return "%s.%s" % (table_name, name)


def _field_owned(fields, field=None):
    """这条值在表侧的字段 id 列表里有没有 field（field=None 表示不看字段，只要值在就算）。"""
    if field is None:
        return True
    want = _norm_field(field)
    return any(_norm_field(owner) == want for owner in fields)


def _table_hit(table, text, field=None):
    """表侧命中：值在，且（带了 field 时）该字段确实持有它。"""
    fields = table.get(text)
    return bool(fields) and _field_owned(fields, field)


def _pop_table(table, text, field=None):
    """从表侧摘一条。

    带 field 时**只摘该字段的那一次出现**（L-19）：值若仍被别的字段持有，就把集合里这条值的
    字段列表重建为"剩下的字段"，值照旧参与三层比对——这正是"新写一条同值"要暴露出来的形态。
    """
    fields = table.get(text)
    if not fields or not _field_owned(fields, field):
        return False
    if field is None:
        del table[text]
        return True
    want = _norm_field(field)
    kept = [owner for owner in fields if _norm_field(owner) != want]
    if kept:
        table[text] = kept
    else:
        del table[text]
    return True


def _page_hit(page, text, path=None):
    """页面侧命中：值在，且（带了 path 时）该文件确实有一处原文。"""
    sites = page.get(text)
    if not sites:
        return False
    return path is None or any(rel == path for rel, _line, _fmt in sites)


def _pop_page(page, text, path=None):
    """从页面侧摘一条；带 path 时只摘该文件的出现，别处仍有原文就把站点列表重建后留着。"""
    sites = page.get(text)
    if not sites or not _page_hit(page, text, path):
        return False
    if path is None:
        del page[text]
        return True
    kept = [site for site in sites if site[0] != path]
    if kept:
        page[text] = kept
    else:
        del page[text]
    return True


def _qual_tag(page_path, table_field):
    """说明行里的限定标记；没有限定就返回空串（无限定条目的输出因此逐字节不变）。"""
    parts = []
    if table_field:
        parts.append("table_field=%s" % table_field)
    if page_path:
        parts.append("page_path=%s" % page_path)
    return "［限定 %s］" % "，".join(parts) if parts else ""


def apply_disclosures(page, table, entries, scope_page=None, scope_table=None):
    """把已披露的残差从两侧集合里摘掉，并校验登记本身没有过期。

    **限定（W9 Task 3 / L-19）**：条目可以带 `table_field`（表名.字段名，如
    `CommonStrings.cancelButton`）与/或 `page_path`（相对 SRC_ROOT 的页面路径）。带了限定的一侧
    只摘"该字段 / 该文件那一次出现"；值若仍被别的字段 / 别的页面持有，就留在集合里继续参与
    [strict]/[A]/[B]（见 [_pop_table] / [_pop_page]）。两个键都不带 = 阶段 1 的**按值**语义
    （两侧整值摘掉），向后兼容。

    返回 (是否成立, 说明行列表)。校验规则（终审第 9 条放宽了第 3 条，见下面粗体那段的括号）：
    * 两边都不在本次的集合里 -> 只提示，不判失败（命令可能只带了共享表的一部分页面）；
    * 只登记了一边的（page 或 table 为 None）：登记的那一边不在 -> 提示；在 -> 摘掉；
    * 两边都登记了却只找得到一边：**先看另一半是不是根本不在这次命令的范围里**。
      scope_page / scope_table 给出"整枝范围"（全部已迁页面 × 全部文案表，见 [_global_sets]）：
      缺失的那一侧若**在整枝范围里存在**，就只是"这次没带它"——提示 + 摘掉能找到的一侧，不失败；
      若连整枝范围里都不存在，那才是"披露与代码不再成对"（有人改了拆分形态却没改登记），**失败**。
      原先不看范围就一律失败，后果是共享词的成对登记让宽组天然不可能退 0
      （`取消` 登记在页面侧、CommonStrings 进了表组之后就成了 invented）。
      白名单仍然会过期：过期判定的参照系从"这次命令带了什么"换成"整个分支还有什么"。
      带限定时，"存在"的判据也一并收紧：字段限定要求该字段仍持有该值，页面限定要求该文件仍有原文。
    """
    notes = []
    ok = True
    for entry in entries:
        page_text = entry.get("page")
        table_text = entry.get("table")
        page_path = entry.get("page_path")
        table_field = entry.get("table_field")
        reason = entry.get("reason", "")
        tag = _qual_tag(page_path, table_field)
        on_page = bool(page_text) and _page_hit(page, page_text, page_path)
        on_table = bool(table_text) and _table_hit(table, table_text, table_field)
        if not on_page and not on_table:
            notes.append("    （未用到）%r / %r 都不在本次集合里——命令没带对应的页面或表，"
                         "不算失败，但这条披露没被复验：%s%s" % (page_text, table_text, reason, tag))
            continue
        if page_text and table_text and on_page != on_table:
            # 只找到一侧：另一半是"这次命令没带"，还是"整枝范围里已经不存在了"？
            if not on_page:
                stale = scope_page is not None and not _page_hit(scope_page, page_text, page_path)
            else:
                stale = scope_table is not None and not _table_hit(scope_table, table_text, table_field)
            if stale:
                notes.append("    （登记过期）%r / %r 只找得到%s一边，另一侧在**整枝范围**里也不存在了"
                             "（那是有人改了拆分形态却没改登记）：%s%s"
                             % (page_text, table_text, "页面" if on_page else "表", reason, tag))
                ok = False
                continue
            notes.append("    （单边在范围）%r / %r 这次只带到了%s那一侧，另一侧在整枝范围里存在、"
                         "只是这条命令没带它（宽窄组合天然如此，不算过期）：%s%s"
                         % (page_text, table_text, "页面" if on_page else "表", reason, tag))
            if on_page:
                _pop_page(page, page_text, page_path)
            else:
                _pop_table(table, table_text, table_field)
            continue
        if on_page:
            _pop_page(page, page_text, page_path)
        if on_table:
            _pop_table(table, table_text, table_field)
        notes.append("    （已披露）page=%r table=%r%s：%s" % (page_text, table_text, tag, reason))
    return ok, notes


def _global_sets(tables_rev):
    """整枝范围：全部已迁页面（各取自己迁移前的原文）× 全部文案表。

    只用来判断"成对登记里缺失的那一侧到底是过期了还是这条命令没带它"（见 [apply_disclosures]
    的第 3 条），所以它**不参与**任何等价性判定，结果按 tables_rev 缓存一次。
    """
    return page_templates(BRANCH_PAGES), table_templates(tables_rev, BRANCH_TABLES)


def table_templates(rev, specs):
    """表侧：从 `val <Marker>` 起、到下一个顶层 `val ` 止，抽中文模板 -> {模板: 字段名}。"""
    found = {}
    for rel, marker in specs:
        src = read(rev, rel)
        start = src.index("val %s" % marker)
        nxt = src.find("\nval ", start + 1)
        region = src[start:nxt if nxt > 0 else len(src)]
        fields = [(m.start(), m.group(1)) for m in FIELD_ASSIGN.finditer(region)]
        for offset, text in literals(region):
            if not CJK.search(text):
                continue
            owner = [name for pos, name in fields if pos <= offset]
            found.setdefault(text, []).append("%s.%s" % (marker, owner[-1] if owner else "?"))
    return found


def strip_values(text):
    return text.replace(VALUE, "")


def collapse_formats(text):
    return FORMAT_SPEC.sub(VALUE, text)


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--pages-rev", default=None,
                    help="给**不带 rev 的** --page 用的 git rev；默认组的每个页面自带自己的 rev")
    ap.add_argument("--tables-rev", default=WORKTREE,
                    help="文案表取的位置（默认 WORKTREE）。**只对已经含全部四十六张表的 rev 可用**"
                         "（本分支上阶段 2 W8 提交起，含之后的 HEAD）：[_global_sets] 会按这个 rev 读满"
                         " BRANCH_TABLES 四十六张，早于它的 rev 直接 `git show … 失败` 退 1。"
                         "理由与实测退出码见文件头「哪些东西今天能钉回历史位置」那一段")
    ap.add_argument("--page", action="append", dest="pages",
                    help="可重复；相对 %s 的页面路径，也可写成 <rev>:路径（同一次里可以混用不同 rev）" % SRC_ROOT)
    ap.add_argument("--table", action="append", dest="tables", help="可重复；表文件#Zh 变量名")
    ap.add_argument("--max-splits", type=int, default=1,
                    help="允许的 Ruling 20 格式串拆分位点条数（默认 1 = Task 7 披露的那一处）；"
                         "出现第二条未披露的同形拆分时退出码变 1")
    ap.add_argument("--disclose", action="append", dest="disclose", default=[],
                    help="临时追加已披露残差：`页面原文` （表侧不再有整串）或 `页面原文=>表侧模板`；"
                         "长期形态是写进 DISCLOSED_RESIDUALS，好让下一个人看到上一轮披露了什么")
    ap.add_argument("--branch", action="store_true",
                    help="用**整枝级**的页面组与表组（本分支迁过的全部页面 × 全部文案表，"
                         "见 BRANCH_PAGES / BRANCH_TABLES）；与 --page/--table 同时给出时以后者为准。"
                         "docs/i18n-stage1-verification.md §6 记录的那条长期复验命令用的就是它")
    args = ap.parse_args()

    if args.pages:
        pages = [parse_page_spec(p, args.pages_rev) for p in args.pages]
    elif args.branch:
        pages = list(BRANCH_PAGES)
    else:
        pages = list(DEFAULT_PAGES)
    if args.tables:
        for t in args.tables:
            if "#" not in t:
                sys.exit("!! --table 需要 `<相对路径>#<Zh 变量名>` 两段形态，收到 %r。\n"
                         "   路径相对 %s（**不要**带 composeApp/src/commonMain/kotlin/ 前缀），例如\n"
                         "   --table com/hstudy/app/i18n/SettingsStrings.kt#SettingsStringsZh\n"
                         "   （docs/i18n-stage1-verification.md §6 原先记录的那条命令就是因为缺 #Variable 段、\n"
                         "    又带了完整前缀，直接 ValueError: not enough values to unpack。）"
                         % (t, SRC_ROOT))
        tables = [t.split("#") for t in args.tables]
    else:
        tables = list(BRANCH_TABLES if args.branch else DEFAULT_TABLES)

    page = page_templates(pages)
    table = table_templates(args.tables_rev, tables)
    scope_page, scope_table = _global_sets(args.tables_rev)

    entries = list(DISCLOSED_RESIDUALS)
    for spec in args.disclose:
        head, sep, tail = spec.partition("=>")
        if sep:
            entries.append({"page": head, "table": tail, "reason": REASON_FROM_CLI})
        else:
            entries.append({"page": head, "table": None, "reason": REASON_FROM_CLI})

    print("页面组（各页取自己的迁移前 rev）: %s" % ", ".join("%s:%s" % (r, os.path.basename(p)) for r, p in pages))
    print("文案表 rev=%s（%d 张表）" % (args.tables_rev, len(tables)))
    occ = {}
    for rev, rel in pages:
        src = read(rev, rel)
        hits = [t for _, t in literals(src) if CJK.search(t)]
        occ[os.path.basename(rel)] = (len(hits), len(set(hits)))
    print("每页（塌掉插值后的中文文案出现次数, 去重）: %s" % occ)
    print("distinct templates pages / tables        : %d / %d" % (len(page), len(table)))

    # 已披露的残差先摘掉（摘之前先校验登记本身没过期），三层比对都在摘掉之后进行。
    disclosed_ok, disclosure_notes = apply_disclosures(page, table, entries, scope_page, scope_table)
    print("\n[disclose] 已披露残差是否仍然成立: %s" % ("YES" if disclosed_ok else "NO（登记过期，见下面）"))
    for note in disclosure_notes:
        print(note)
    print("distinct templates after disclosures      : %d / %d" % (len(page), len(table)))

    # strict 层：数字格式串不塌，因此 Ruling 20 的拆分位点会在这里暴露出来。
    strict_only_page = sorted(set(page) - set(table))
    strict_only_table = sorted(set(table) - set(page))
    identical = len(set(page) & set(table))
    print("\n[strict] 整串逐字节相同（数值位塌缩、格式串不塌）: %d 条" % identical)
    print("[strict] 仅页面有: %d %s" % (len(strict_only_page), ["%r" % t for t in strict_only_page]))
    print("[strict] 仅表里有: %d %s" % (len(strict_only_table), ["%r" % t for t in strict_only_table]))
    splits = sorted(text for text, sites in page.items() if any(fmt for _rel, _line, fmt in sites))
    print("[strict] Ruling 20 拆分位点（页面的数字格式串内部带单位）: %d 条" % len(splits))
    for text in splits:
        for rel, lineno, _ in page[text]:
            print("           页面 %s:%d  %-12r -> 表 %s" % (rel, lineno, text, table.get(collapse_formats(text), "未找到同形模板")))

    # strict 残差是否**全部**由上面点名的拆分位点解释：解释不了的那几条就是"第二条拆分"或
    # "某个 token 既不在页面也不在表里"，原先只有 [A]/[B] 参与退出码，它们会被归一化掉、闸门看不见。
    split_page = {t for t in strict_only_page if any(fmt for _rel, _line, fmt in page[t])}
    unexplained_page = sorted(set(strict_only_page) - split_page)
    explained_table = {collapse_formats(t) for t in split_page}
    unexplained_table = sorted(set(strict_only_table) - explained_table)
    strict_clean = not unexplained_page and not unexplained_table
    splits_allowed = len(splits) <= args.max_splits
    print("[strict] 残差能否全部由拆分位点解释: %s（解释不了: 页面 %d / 表里 %d）"
          % ("YES" if strict_clean else "NO", len(unexplained_page), len(unexplained_table)))
    for text in unexplained_page:
        print("    strict 残差、非拆分位点（页面有）: %r  来自 %s"
              % (text, ["%s:%d" % site[:2] for site in page[text]]))
    for text in unexplained_table:
        print("    strict 残差、非拆分位点（表里有）: %r  字段 %s" % (text, table[text]))
    print("[strict] 拆分位点条数是否在上限内: %s（%d 条，--max-splits=%d）"
          % ("YES" if splits_allowed else "NO", len(splits), args.max_splits))

    # [A]：格式串也塌成数值位，比较模板集合。
    norm_page = {collapse_formats(t) for t in page}
    missing = sorted(norm_page - set(table))
    invented = sorted(set(table) - norm_page)
    print("\n[A] full template incl. value slots identical : %s (%d missing, %d invented)"
          % ("YES" if not missing and not invented else "NO", len(missing), len(invented)))
    for text in missing:
        raw = miss_raw(page, text)
        print("    页面有、表里没有: %r  来自 %s" % (text, ["%s:%d" % site[:2] for site in page.get(raw, [])]))
    for text in invented:
        print("    表里有、页面没有: %r  字段 %s" % (text, table[text]))

    # [B]：只剩中文文案本身（空格/标点/emoji 都参与比较）。
    copy_page = sorted({strip_values(collapse_formats(t)) for t in page if strip_values(collapse_formats(t)).strip()})
    copy_table = sorted({strip_values(t) for t in table if strip_values(t).strip()})
    diff = [t for t in copy_page if t not in copy_table] + [t for t in copy_table if t not in copy_page]
    print("[B] Chinese copy text alone (spaces included) : %s, %d difference"
          % ("YES" if not diff else "NO", len(diff)))
    print("    distinct Chinese copy texts compared      : %d / %d" % (len(copy_page), len(copy_table)))
    for text in diff:
        print("    差异: %r" % text)
    exit_ok = (not missing and not invented and not diff and strict_clean and splits_allowed and disclosed_ok)
    print("\n退出码: %s（五个条件 %s 都成立才 0；残差可以是格式串拆分、也可以是 DISCLOSED_RESIDUALS "
          "里登记的已披露拆分，两者都不成立的那条就是要改的代码或要补的披露）"
          % (0 if exit_ok else 1,
             "[A] / [B] / [strict] 残差可解释 / 拆分条数在上限内 / 披露登记未过期"))
    return 0 if exit_ok else 1


def miss_raw(page, norm_text):
    """把归一化后的模板反查回页面原始模板（用于打印来源行号）。"""
    for raw in page:
        if collapse_formats(raw) == norm_text:
            return raw
    return None


if __name__ == "__main__":
    sys.exit(main())
