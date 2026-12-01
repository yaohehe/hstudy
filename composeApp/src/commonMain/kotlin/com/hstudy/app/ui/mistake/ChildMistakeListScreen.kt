// v3.3.1 D-01：窄屏（Compact）分支废弃无滚动 Column 嵌套，改为单一顶层 LazyColumn（状态面板/筛选栏为前置 item），错题卡恢复可触达
package com.hstudy.app.ui.mistake

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.draw.clip
import com.hstudy.app.ui.theme.WindowSizeClass
import com.hstudy.app.ui.theme.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hstudy.app.AppGraph
import com.hstudy.app.data.local.entity.MistakeEntity
import com.hstudy.app.data.local.entity.MistakeSubject
import com.hstudy.app.i18n.LocalDisplayLanguage
import com.hstudy.app.i18n.LocalStrings
import com.hstudy.app.ui.child.BonusClaimGuard
import com.hstudy.app.ui.common.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal data class MistakeListStats(
    val dueForReview: List<MistakeEntity>,
    val weakestSubject: MistakeSubject?,
    val reviewForecast: List<Int>,
)

internal fun deriveMistakeListStats(
    records: List<MistakeEntity>,
    now: Long = com.hstudy.app.ui.dt.nowMillis(),
): MistakeListStats {
    val due = ArrayList<MistakeEntity>()
    val subjectCounts = IntArray(MistakeSubject.entries.size)
    val masteredCounts = IntArray(MistakeSubject.entries.size)
    val forecast = IntArray(7)
    val format = com.hstudy.app.ui.dt.SimpleDateFormat("yyyy-MM-dd", com.hstudy.app.ui.dt.Locale.getDefault())
    val forecastDates = (0..6).map { offset ->
        com.hstudy.app.ui.dt.Calendar.getInstance().apply {
            timeInMillis = now
            add(com.hstudy.app.ui.dt.Calendar.DAY_OF_YEAR, offset)
        }.let { format.format(it.time) }
    }
    val forecastIndex = forecastDates.withIndex().associate { it.value to it.index }

    records.forEach { mistake ->
        val subjectIndex = mistake.subject.ordinal
        subjectCounts[subjectIndex]++
        if (mistake.isMastered) {
            masteredCounts[subjectIndex]++
            return@forEach
        }
        val nextReviewAt = SpacedRepetition.nextReviewAt(mistake)
        if (now >= nextReviewAt) due.add(mistake)
        val nextDate = format.format(com.hstudy.app.ui.dt.Date(nextReviewAt))
        val index = forecastIndex[nextDate]
        if (index != null) forecast[index]++ else if (nextDate <= forecastDates[0]) forecast[0]++
    }

    var weakestSubject: MistakeSubject? = null
    var weakestRate = Float.POSITIVE_INFINITY
    MistakeSubject.entries.forEach { subject ->
        val count = subjectCounts[subject.ordinal]
        if (count < 2) return@forEach
        val mastered = masteredCounts[subject.ordinal]
        if (mastered >= count) return@forEach
        val rate = mastered.toFloat() / count
        if (rate < weakestRate) {
            weakestRate = rate
            weakestSubject = subject
        }
    }
    return MistakeListStats(due, weakestSubject, forecast.toList())
}

@Composable
fun ChildMistakeListScreen(
    onNavigateBack: () -> Unit,
    onAddMistake: () -> Unit,
    onViewDetail: (Long) -> Unit,
    windowSizeClass: WindowSizeClass
) {
    val app = AppGraph
    val strings = LocalStrings.current.mistakeList
    val displayLanguage = LocalDisplayLanguage.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val allMistakes by app.mistakeRepository.getAllMistakes().collectAsState(initial = emptyList())
    val masteredCount by app.mistakeRepository.getMasteredCount().collectAsState(initial = 0)
    val reviewReminderEnabled by app.userPreferences.reviewReminderEnabled.collectAsState(initial = false)
    val reviewReminderHour by app.userPreferences.reviewReminderHour.collectAsState(initial = 19)

    // 连续复习天数 streak（强化每日复习习惯，间隔复习效果取决于坚持）
    val allReviews by app.mistakeRepository.getReviewsSince(0L).collectAsState(initial = emptyList())
    val reviewStreak = remember(allReviews) {
        val fmt = com.hstudy.app.ui.dt.SimpleDateFormat("yyyy-MM-dd", com.hstudy.app.ui.dt.Locale.getDefault())
        val reviewDates = allReviews.map { fmt.format(com.hstudy.app.ui.dt.Date(it.reviewedAt)) }.toSet()
        val cal = com.hstudy.app.ui.dt.Calendar.getInstance()
        var streak = 0
        // 今天还没复习时，从昨天算起（streak 仍延续）
        if (fmt.format(cal.time) !in reviewDates) cal.add(com.hstudy.app.ui.dt.Calendar.DAY_OF_YEAR, -1)
        while (fmt.format(cal.time) in reviewDates) {
            streak++
            cal.add(com.hstudy.app.ui.dt.Calendar.DAY_OF_YEAR, -1)
        }
        streak
    }

    // 连续复习里程碑奖励（巩固每日复习习惯）
    val claimedReviewMilestones by app.userPreferences.claimedReviewStreakMilestones.collectAsState(initial = emptySet())
    val reviewStreakMilestones = remember { listOf(3 to 3, 7 to 8, 14 to 15, 30 to 30) }
    val claimableReviewMilestone = reviewStreakMilestones.firstOrNull { (days, _) -> reviewStreak >= days && days !in claimedReviewMilestones }
    // D-13（v3.3.2，D-09 同型）：连续复习里程碑领取的 in-flight 互斥。时序统一为
    // "先原子置 claimed（UserPreferences CAS）、再入账"，按钮 enabled 读 guard.isClaimingBonus。
    val bonusClaimGuard = remember { BonusClaimGuard() }

    var selectedSubject by remember { mutableStateOf<MistakeSubject?>(null) }
    var showOnlyUnmastered by remember { mutableStateOf(false) }
    var showOnlyDue by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val mistakeStats = remember(allMistakes) { deriveMistakeListStats(allMistakes) }
    val dueForReview = mistakeStats.dueForReview
    val weakestSubject = mistakeStats.weakestSubject
    val reviewForecast = mistakeStats.reviewForecast

    // 复习打卡日历（过去28天复习记录可视化，激励坚持不断链）
    val reviewCalendar = remember(allReviews) {
        val fmt = com.hstudy.app.ui.dt.SimpleDateFormat("yyyy-MM-dd", com.hstudy.app.ui.dt.Locale.getDefault())
        val reviewDates = allReviews.map { fmt.format(com.hstudy.app.ui.dt.Date(it.reviewedAt)) }.toSet()
        (27 downTo 0).map { daysAgo ->
            val cal = com.hstudy.app.ui.dt.Calendar.getInstance().apply { add(com.hstudy.app.ui.dt.Calendar.DAY_OF_YEAR, -daysAgo) }
            fmt.format(cal.time) in reviewDates
        }
    }

    val filtered = remember(allMistakes, selectedSubject, showOnlyUnmastered, showOnlyDue, searchQuery) {
        if (selectedSubject == null && !showOnlyUnmastered && !showOnlyDue && searchQuery.isBlank()) {
            allMistakes
        } else {
            allMistakes.filter { m ->
                (selectedSubject == null || m.subject == selectedSubject) &&
                    (!showOnlyUnmastered || !m.isMastered) &&
                    (!showOnlyDue || SpacedRepetition.isDueForReview(m)) &&
                    (searchQuery.isBlank() ||
                        m.title.contains(searchQuery, ignoreCase = true) ||
                        m.content.contains(searchQuery, ignoreCase = true) ||
                        m.wrongReason.contains(searchQuery, ignoreCase = true) ||
                        m.correctMethod.contains(searchQuery, ignoreCase = true))
            }
        }
    }

    // 交互回调（双栏/单栏共用）
    val onWeakSubjectClick: (MistakeSubject) -> Unit = { subj ->
        selectedSubject = subj; showOnlyUnmastered = true; showOnlyDue = false
    }
    val onDueClick: () -> Unit = { showOnlyDue = true }
    val onToggleMastered: (MistakeEntity) -> Unit = { mistake ->
        scope.launch {
            app.mistakeRepository.setMastered(mistake.id, !mistake.isMastered)
            com.hstudy.app.ui.common.AchievementManager.evaluate(app)
        }
    }
    val onReview: (MistakeEntity) -> Unit = { mistake ->
        scope.launch {
            // P0-01（规则 6：仅复习 +1，间隔复习无对错自评）：审批申请由 reviewMistake 内部走统一
            // checkIn(bizKey=MISTAKE_REV:…) 登记，UI 不再直调 submitApproval（旧直提 +3 是失控分值）
            app.mistakeRepository.reviewMistake(mistake.id, points = 1, note = "间隔复习")
            app.userPreferences.boostPetMood(2)
            com.hstudy.app.ui.common.AchievementManager.evaluate(app)
            val updated = app.mistakeRepository.getMistakeById(mistake.id)
            val nextLabel = updated?.let { SpacedRepetition.nextReviewLabel(it, displayLanguage) } ?: ""
            snackbarHostState.showSnackbar(strings.reviewPendingMessage(1, nextLabel))
        }
    }

    val isWideScreen = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    Scaffold(
        topBar = {
            HStudyTopBar(
                title = strings.title,
                onNavigateBack = onNavigateBack,
                actions = {
                    Text(strings.masteredBadge(masteredCount), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp))
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddMistake) {
                Icon(Icons.Filled.Add, contentDescription = strings.addContentDescription)
            }
        }
    ) { padding ->
        if (isWideScreen) {
            // ===== 宽屏/横屏：双栏布局，左侧状态面板可滚动，右侧筛选+错题列表，保证列表有充足可视空间 =====
            Row(modifier = Modifier.padding(padding).fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 88.dp)
                ) {
                    StatusCardsPanel(
                        app = app, scope = scope, snackbarHostState = snackbarHostState,
                        allMistakes = allMistakes, masteredCount = masteredCount,
                        reviewStreak = reviewStreak, claimableReviewMilestone = claimableReviewMilestone,
                        bonusClaimGuard = bonusClaimGuard,
                        reviewCalendar = reviewCalendar, reviewForecast = reviewForecast,
                        weakestSubject = weakestSubject, dueForReview = dueForReview,
                        reviewReminderEnabled = reviewReminderEnabled, reviewReminderHour = reviewReminderHour,
                        onWeakSubjectClick = onWeakSubjectClick, onDueClick = onDueClick
                    )
                }
                Divider(modifier = Modifier.fillMaxHeight().width(1.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    FilterBar(
                        searchQuery = searchQuery, onSearchChange = { searchQuery = it },
                        selectedSubject = selectedSubject, onSelectSubject = { selectedSubject = it },
                        showOnlyUnmastered = showOnlyUnmastered, onToggleUnmastered = { showOnlyUnmastered = !showOnlyUnmastered },
                        showOnlyDue = showOnlyDue, onToggleDue = { showOnlyDue = !showOnlyDue },
                        dueCount = dueForReview.size
                    )
                    MistakeListContent(
                        windowSizeClass = windowSizeClass, filtered = filtered,
                        onViewDetail = onViewDetail, onToggleMastered = onToggleMastered, onReview = onReview
                    )
                }
            }
        } else {
            // ===== 窄屏/竖屏（D-01）：单一顶层 LazyColumn，状态面板与筛选栏作为前置 item，底部留 88dp FAB 空间 =====
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "status_panel") {
                    StatusCardsPanel(
                        app = app, scope = scope, snackbarHostState = snackbarHostState,
                        allMistakes = allMistakes, masteredCount = masteredCount,
                        reviewStreak = reviewStreak, claimableReviewMilestone = claimableReviewMilestone,
                        bonusClaimGuard = bonusClaimGuard,
                        reviewCalendar = reviewCalendar, reviewForecast = reviewForecast,
                        weakestSubject = weakestSubject, dueForReview = dueForReview,
                        reviewReminderEnabled = reviewReminderEnabled, reviewReminderHour = reviewReminderHour,
                        onWeakSubjectClick = onWeakSubjectClick, onDueClick = onDueClick
                    )
                }
                item(key = "filter_bar") {
                    FilterBar(
                        searchQuery = searchQuery, onSearchChange = { searchQuery = it },
                        selectedSubject = selectedSubject, onSelectSubject = { selectedSubject = it },
                        showOnlyUnmastered = showOnlyUnmastered, onToggleUnmastered = { showOnlyUnmastered = !showOnlyUnmastered },
                        showOnlyDue = showOnlyDue, onToggleDue = { showOnlyDue = !showOnlyDue },
                        dueCount = dueForReview.size
                    )
                }
                if (filtered.isEmpty()) {
                    item(key = "empty_state") {
                        // 原 MistakeListContent 空状态 Box，去掉 fillMaxSize 改自然高度（嵌入 LazyColumn item）
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("📖", style = MaterialTheme.typography.displayLarge)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(strings.emptyState, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { mistake ->
                        MistakeCard(
                            mistake = mistake,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            onClick = { onViewDetail(mistake.id) },
                            onToggleMastered = { onToggleMastered(mistake) },
                            onReview = { onReview(mistake) }
                        )
                    }
                }
            }
        }
    }
}

// ===== 状态卡片面板：连续复习streak、打卡日历、清零进度、7天计划、薄弱科目、待复习提醒、提醒开关 =====
@Composable
private fun StatusCardsPanel(
    app: AppGraph,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    allMistakes: List<MistakeEntity>,
    masteredCount: Int,
    reviewStreak: Int,
    claimableReviewMilestone: Pair<Int, Int>?,
    bonusClaimGuard: BonusClaimGuard,
    reviewCalendar: List<Boolean>,
    reviewForecast: List<Int>,
    weakestSubject: MistakeSubject?,
    dueForReview: List<MistakeEntity>,
    reviewReminderEnabled: Boolean,
    reviewReminderHour: Int,
    onWeakSubjectClick: (MistakeSubject) -> Unit,
    onDueClick: () -> Unit
) {
    val strings = LocalStrings.current.mistakeList
    val shared = LocalStrings.current.mistake
    // ===== 连续复习 streak（强化每日复习习惯）=====
    if (allMistakes.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🔥", style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.streakTitle(reviewStreak), style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text(
                                    when {
                                        reviewStreak >= 7 -> strings.streakEncouragementHigh
                                        reviewStreak >= 3 -> strings.streakEncouragementMid
                                        reviewStreak > 0 -> strings.streakEncouragementStart
                                        else -> strings.streakEncouragementNone
                                    },
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                        // 连续复习里程碑奖励（坚持复习有惊喜）
                        if (claimableReviewMilestone != null) {
                            val (days, bonus) = claimableReviewMilestone!!
                            Button(
                                onClick = {
                                    scope.launch {
                                        // D-13（D-09 同型）：先原子置 claimed，赢下 CAS 的那次协程才 adjustPoints 入账；
                                        // 第二击被 guard 当场拒绝（不排队补发）。
                                        // D-13 fix round 1：note 改 `bonus_review:<days>` 纯 ASCII 业务键（D-12 同型，
                                        // 中文原文逐字节进 ChildPointsStrings.bonusReview 渲染派生，旧中文记录 passthrough）。
                                        bonusClaimGuard.claim(
                                            tryClaim = { app.userPreferences.tryClaimReviewStreakMilestone(days) },
                                            onClaimed = {
                                                app.pointRepository.adjustPoints(bonus, BonusNoteKeys.review(days))
                                                com.hstudy.app.ui.common.AchievementManager.evaluate(app)
                                                snackbarHostState.showSnackbar(strings.milestoneClaimedMessage(days, bonus))
                                            }
                                        )
                                    }
                                },
                                enabled = !bonusClaimGuard.isClaimingBonus,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(strings.milestoneClaimButton(days, bonus)) }
                        }
                    }
                }
            }

            // ===== 复习打卡日历（过去28天复习记录可视化，激励坚持不断链）=====
            if (allMistakes.isNotEmpty()) {
                val reviewedDays = reviewCalendar.count { it }
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(strings.calendarTitle, style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(strings.calendarSummary(reviewedDays), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (week in 0 until 4) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for (day in 0 until 7) {
                                        val reviewed = reviewCalendar[week * 7 + day]
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(16.dp)
                                                .background(
                                                    if (reviewed) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                                                    MaterialTheme.shapes.extraSmall
                                                )
                                        )
                                    }
                                }
                            }
                        }
                        Text(strings.calendarHint, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // ===== 错题清零进度 + 掌握里程碑激励 =====
            if (allMistakes.isNotEmpty()) {
                val masteryMilestones = listOf(5 to strings.milestoneName5, 15 to strings.milestoneName15, 30 to strings.milestoneName30, 50 to strings.milestoneName50, 100 to strings.milestoneName100)
                val total = allMistakes.size
                val progress = masteredCount.toFloat() / total
                val nextMilestone = masteryMilestones.firstOrNull { it.first > masteredCount }

                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(strings.masteryProgressTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f))
                            Text("$masteredCount/$total", style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        // 掌握度进度：M3 弹簧动画 + shapes.small 8dp 圆角轨道（指令 3.4-错题2）
                        val animatedMastery by animateFloatAsState(
                            targetValue = progress,
                            animationSpec = spring(dampingRatio = 0.75f),
                            label = "masteryProgress"
                        )
                        LinearProgressIndicator(
                            progress = animatedMastery,
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(MaterialTheme.shapes.small),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        if (nextMilestone != null) {
                            val need = nextMilestone.first - masteredCount
                            Text(strings.masteryNextHint(need, nextMilestone.second),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        } else {
                            Text(strings.masteryAllUnlocked,
                                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }

            // ===== 未来7天复习计划预览（提前看见复习节奏）=====
            if (allMistakes.isNotEmpty() && reviewForecast.sum() > 0) {
                val forecastLabels = strings.forecastLabels
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.forecastTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            reviewForecast.forEachIndexed { index, count ->
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$count", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(14.dp)
                                            .height((count * 5 + 4).dp)
                                            .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(forecastLabels[index], style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // 薄弱科目快速复习（把掌握度分析转化为行动）
            if (weakestSubject != null) {
                val weakName = when (weakestSubject) {
                    MistakeSubject.MATH -> shared.subjectMath; MistakeSubject.CHINESE -> shared.subjectChinese
                    MistakeSubject.ENGLISH -> shared.subjectEnglish; MistakeSubject.SCIENCE -> shared.subjectScience; else -> shared.subjectOther
                }
                Card(
                    onClick = { onWeakSubjectClick(weakestSubject) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🎯", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.weakSubjectTitle(weakName), style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            Text(strings.weakSubjectHint(weakName), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }

            // 今日待复习提醒横幅（艾宾浩斯遗忘曲线：及时复习记得牢）
            if (dueForReview.isNotEmpty()) {
                Card(
                    onClick = onDueClick,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🔔", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.dueBannerTitle(dueForReview.size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(strings.dueBannerHint, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }

            // ===== 每日复习提醒开关（让间隔复习真正落实到日常）=====
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⏰", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.reminderTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(strings.reminderHint, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = reviewReminderEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    app.userPreferences.setReviewReminder(enabled, reviewReminderHour)
                                    if (enabled) {
                                        ReviewReminderReceiver.schedule(reviewReminderHour)
                                        snackbarHostState.showSnackbar(strings.reminderOnMessage(reviewReminderHour))
                                    } else {
                                        ReviewReminderReceiver.cancel()
                                        snackbarHostState.showSnackbar(strings.reminderOffMessage)
                                    }
                                }
                            }
                        )
                    }
                    if (reviewReminderEnabled) {
                        Text(strings.reminderTimeLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(17, 18, 19, 20, 21).forEach { h ->
                                FilterChip(
                                    selected = reviewReminderHour == h,
                                    onClick = {
                                        scope.launch {
                                            app.userPreferences.setReviewReminder(true, h)
                                            ReviewReminderReceiver.schedule(h)
                                        }
                                    },
                                    label = { Text(strings.reminderHourChip(h)) }
                                )
                            }
                        }
                    }
                }
            }
}

// ===== 筛选栏：搜索框 + 科目筛选 + 未掌握/待复习筛选 =====
@Composable
private fun FilterBar(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedSubject: MistakeSubject?,
    onSelectSubject: (MistakeSubject?) -> Unit,
    showOnlyUnmastered: Boolean,
    onToggleUnmastered: () -> Unit,
    showOnlyDue: Boolean,
    onToggleDue: () -> Unit,
    dueCount: Int
) {
    val strings = LocalStrings.current.mistakeList
    val shared = LocalStrings.current.mistake
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        placeholder = { Text(strings.searchPlaceholder) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = strings.clearSearchContentDescription)
                }
            }
        },
        singleLine = true
    )
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(selected = selectedSubject == null, onClick = { onSelectSubject(null) }, label = { Text(strings.filterAll) })
        FilterChip(selected = selectedSubject == MistakeSubject.MATH, onClick = { onSelectSubject(if (selectedSubject == MistakeSubject.MATH) null else MistakeSubject.MATH) }, label = { Text(shared.subjectMath) })
        FilterChip(selected = selectedSubject == MistakeSubject.CHINESE, onClick = { onSelectSubject(if (selectedSubject == MistakeSubject.CHINESE) null else MistakeSubject.CHINESE) }, label = { Text(shared.subjectChinese) })
        FilterChip(selected = selectedSubject == MistakeSubject.ENGLISH, onClick = { onSelectSubject(if (selectedSubject == MistakeSubject.ENGLISH) null else MistakeSubject.ENGLISH) }, label = { Text(shared.subjectEnglish) })
    }
    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        FilterChip(
            selected = showOnlyUnmastered,
            onClick = onToggleUnmastered,
            label = { Text(strings.filterUnmasteredOnly) },
            leadingIcon = if (showOnlyUnmastered) {{ Icon(Icons.Filled.FilterAlt, contentDescription = null, modifier = Modifier.size(16.dp)) }} else null
        )
        Spacer(modifier = Modifier.width(6.dp))
        FilterChip(
            selected = showOnlyDue,
            onClick = onToggleDue,
            label = { Text(strings.filterDue(dueCount)) }
        )
    }
}

// ===== 错题列表内容（仅服务宽屏双栏右栏；窄屏已由顶层 LazyColumn 直接渲染，见 D-01）=====
@Composable
private fun MistakeListContent(
    windowSizeClass: WindowSizeClass,
    filtered: List<MistakeEntity>,
    onViewDetail: (Long) -> Unit,
    onToggleMastered: (MistakeEntity) -> Unit,
    onReview: (MistakeEntity) -> Unit
) {
    val strings = LocalStrings.current.mistakeList
    if (filtered.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(40.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("📖", style = MaterialTheme.typography.displayLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(strings.emptyState, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        ResponsiveContent(windowSizeClass = windowSizeClass, modifier = Modifier.fillMaxSize()) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Spacer(modifier = Modifier.height(4.dp)) }
                items(filtered, key = { it.id }) { mistake ->
                    MistakeCard(
                        mistake = mistake,
                        onClick = { onViewDetail(mistake.id) },
                        onToggleMastered = { onToggleMastered(mistake) },
                        onReview = { onReview(mistake) }
                    )
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
private fun MistakeCard(
    mistake: MistakeEntity,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleMastered: () -> Unit,
    onReview: () -> Unit
) {
    val strings = LocalStrings.current.mistakeList
    val shared = LocalStrings.current.mistake
    val displayLanguage = LocalDisplayLanguage.current
    val isDue = SpacedRepetition.isDueForReview(mistake)
    val bgColor by animateColorAsState(
        when {
            mistake.isMastered -> MaterialTheme.colorScheme.secondaryContainer
            isDue -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        label = "bg"
    )
    val subjectEmoji = when (mistake.subject) {
        MistakeSubject.MATH -> "🔢"
        MistakeSubject.CHINESE -> "📝"
        MistakeSubject.ENGLISH -> "🔤"
        MistakeSubject.SCIENCE -> "🔬"
        MistakeSubject.OTHER -> "📋"
    }
    val subjectName = when (mistake.subject) {
        MistakeSubject.MATH -> shared.subjectMath
        MistakeSubject.CHINESE -> shared.subjectChinese
        MistakeSubject.ENGLISH -> shared.subjectEnglish
        MistakeSubject.SCIENCE -> shared.subjectScience
        MistakeSubject.OTHER -> shared.subjectOther
    }

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(subjectEmoji, style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(mistake.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    if (mistake.photoPath.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("📷", style = MaterialTheme.typography.labelSmall)
                    }
                    if (isDue) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.dueBadge, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(subjectName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(SpacedRepetition.proficiencyLabel(mistake.reviewCount, displayLanguage),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // 下次复习时间（让间隔复习计划透明可见）
                    if (!mistake.isMastered) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("📅 ${SpacedRepetition.nextReviewLabel(mistake, displayLanguage)}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
                // 掌握进度条（复习次数/5，达5次即巩固，让复习进度可视化）
                if (!mistake.isMastered) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val animatedCardMastery by animateFloatAsState(
                        targetValue = (mistake.reviewCount / 5f).coerceIn(0f, 1f),
                        animationSpec = spring(dampingRatio = 0.75f),
                        label = "cardMasteryProgress"
                    )
                    LinearProgressIndicator(
                        progress = animatedCardMastery,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(MaterialTheme.shapes.small),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                }
            }
            // 复习按钮（未掌握时显示；触控高度 ≥48dp，§3.2.3）
            if (!mistake.isMastered) {
                FilledTonalButton(
                    onClick = onReview,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) { Text(strings.reviewButton, style = MaterialTheme.typography.labelMedium) }
                Spacer(modifier = Modifier.width(4.dp))
            }
            // 掌握切换按钮
            IconButton(onClick = onToggleMastered) {
                if (mistake.isMastered) {
                    Text("✅", style = MaterialTheme.typography.titleMedium)
                } else {
                    Icon(Icons.Filled.RadioButtonUnchecked, contentDescription = strings.markMasteredContentDescription,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
