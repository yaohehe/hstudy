package com.hstudy.app.ui.parent

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import com.hstudy.app.ui.theme.WindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.hstudy.app.AppGraph
import com.hstudy.app.data.backup.BackupHelper
import com.hstudy.app.i18n.AppLanguage
import com.hstudy.app.i18n.CanonicalParentSettingsText
import com.hstudy.app.i18n.LocalDisplayLanguage
import com.hstudy.app.i18n.LocalStrings
import com.hstudy.app.i18n.SyncDiagnosticAdapter
import com.hstudy.app.i18n.appLanguageFromStorage
import com.hstudy.app.i18n.localizedPresetText
import com.hstudy.app.platform.AnalyticsEvent
import com.hstudy.app.platform.AnalyticsReporter
import com.hstudy.app.platform.DiagnosticsReporter
import com.hstudy.app.platform.Platform
import com.hstudy.app.platform.ShareResult
import com.hstudy.app.platform.platformAppVersion
import com.hstudy.app.platform.restartApp
import com.hstudy.app.security.SealedBackup
import com.hstudy.app.ui.common.HStudyTopBar
import com.hstudy.app.ui.common.minimumTouchTarget
import com.hstudy.app.ui.common.ReminderPermissionCard
import com.hstudy.app.ui.common.ResponsiveContent
import com.hstudy.app.ui.sync.FamilySyncExportShareButton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Composable
fun ParentSettingsScreen(
    onNavigateBack: () -> Unit,
    windowSizeClass: WindowSizeClass
) {
    val strings = LocalStrings.current.settings
    val common = LocalStrings.current.common
    val displayLanguage = LocalDisplayLanguage.current
    val app = AppGraph
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasPassword by remember { mutableStateOf(false) }
    var deviceName by remember { mutableStateOf("") }
    var isTransferring by remember { mutableStateOf(false) }
    var childProgress by remember { mutableStateOf<com.hstudy.app.data.sync.ChildProgressSummary?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var isBackingUp by remember { mutableStateOf(false) }
    var isImportingBackup by remember { mutableStateOf(false) }
    var restoreCompleted by remember { mutableStateOf(false) }
    var showPrivacySummary by remember { mutableStateOf(false) }
    // v3.3.5 P0-2 备份加密：导出前问家长密码、封存后展示恢复码、导入时解锁
    var showExportSecretDialog by remember { mutableStateOf(false) }
    var exportSecretInput by remember { mutableStateOf("") }
    var exportSecretError by remember { mutableStateOf<String?>(null) }
    var pendingSealed by remember { mutableStateOf<SealedBackup?>(null) }
    var pendingImportText by remember { mutableStateOf<String?>(null) }
    var importSecretInput by remember { mutableStateOf("") }
    var importSecretError by remember { mutableStateOf<String?>(null) }
    val appVersion = remember { platformAppVersion() }

    // 导入孩子进度报告：跨平台改用 Platform.fileSharer 文本选择器
    // （替代 ActivityResultContracts.OpenDocument + context/uri 版本）
    val importProgress: () -> Unit = {
        scope.launch {
            val requestId = Platform.fileSharer.pickTextFile()
            if (requestId.isEmpty()) return@launch
            val text = Platform.fileSharer.observePickedText(requestId).first() ?: return@launch
            isTransferring = true
            val result = com.hstudy.app.data.sync.FamilySyncHelper.importProgressReport(text)
            if (result.isSuccess) {
                childProgress = result.getOrNull()
                snackbarHostState.showSnackbar(strings.progressImportedMessage)
            } else {
                result.exceptionOrNull()?.let { DiagnosticsReporter.recordNonFatal("sync", it) }
                snackbarHostState.showSnackbar(
                    strings.childProgressImportFailedMessage(
                        result.exceptionOrNull()?.message?.let { SyncDiagnosticAdapter.localize(it, displayLanguage) }
                    )
                )
            }
            isTransferring = false
        }
    }

    // 封存与分享刻意分两步：恢复码必须在文件发出之前被用户抄下。合并成一步的话，
    // 恢复码会在无人记录的情况下被发出去，而忘记家长密码时它是解开备份的唯一出路。
    val sealForExport: (String?) -> Unit = { secret ->
        scope.launch {
            isBackingUp = true
            showExportSecretDialog = false
            BackupHelper.sealBackup(secret).fold(
                onSuccess = { sealed -> pendingSealed = sealed },
                onFailure = {
                    DiagnosticsReporter.recordNonFatal("backup", it)
                    snackbarHostState.showSnackbar(
                        strings.backupFailureMessage(
                            it.message?.let { raw -> SyncDiagnosticAdapter.localize(raw, displayLanguage) }
                        )
                    )
                }
            )
            isBackingUp = false
        }
    }

    val installBackup: (String, String?) -> Unit = { text, secret ->
        scope.launch {
            isImportingBackup = true
            pendingImportText = null
            BackupHelper.importBackup(text, secret).fold(
                onSuccess = { outcome ->
                    if (outcome.legacyPlaintext) {
                        // v1 明文备份照旧可用，但必须说清它没加密，否则用户以为自己已有安全备份。
                        snackbarHostState.showSnackbar(strings.legacyBackupImportedWarning)
                    }
                    showRestoreConfirm = true
                },
                onFailure = {
                    DiagnosticsReporter.recordNonFatal("restore", it)
                    snackbarHostState.showSnackbar(
                        strings.restoreFailureMessage(
                            it.message?.let { raw -> SyncDiagnosticAdapter.localize(raw, displayLanguage) }
                        )
                    )
                }
            )
            isImportingBackup = false
        }
    }

    LaunchedEffect(Unit) {
        hasPassword = app.userPreferences.hasParentPassword.first()
        deviceName = app.userPreferences.deviceName.first() ?: ""
    }

    // 密码设置对话框
    var showPasswordDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { HStudyTopBar(title = strings.pageTitle, onNavigateBack = onNavigateBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            ResponsiveContent(
                windowSizeClass = windowSizeClass,
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Column(modifier = Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {

                    // ===== 家长密码 =====
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(strings.passwordCardTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (hasPassword) strings.passwordSetNote
                                else strings.passwordMissingNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { showPasswordDialog = true }) {
                                    Text(if (hasPassword) strings.changePasswordButton else strings.setPasswordButton)
                                }
                                if (hasPassword) {
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            app.userPreferences.clearParentPassword()
                                            hasPassword = false
                                            snackbarHostState.showSnackbar(strings.passwordClearedMessage)
                                        }
                                    }) {
                                        Text(strings.clearPasswordButton)
                                    }
                                }
                            }
                        }
                    }

                    // ===== 每周学习周报推送 =====
                    val weeklyReportEnabled by app.userPreferences.weeklyReportEnabled.collectAsState(initial = false)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.weeklyReportTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(strings.weeklyReportNote,
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = weeklyReportEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        app.userPreferences.setWeeklyReportEnabled(enabled)
                                        if (enabled) {
                                            WeeklyReportReceiver.schedule()
                                            snackbarHostState.showSnackbar(strings.weeklyReportOnMessage)
                                        } else {
                                            WeeklyReportReceiver.cancel()
                                            snackbarHostState.showSnackbar(strings.weeklyReportOffMessage)
                                        }
                                    }
                                }
                            )
                        }
                    }

                    ReminderPermissionCard()

                    // ===== 数据备份与恢复 =====
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(strings.backupCardTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(strings.backupNote,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    isBackingUp = true
                                    scope.launch {
                                        val result = BackupHelper.backup()
                                        isBackingUp = false
                                        result.fold(
                                            onSuccess = {
                                                AnalyticsReporter.log(AnalyticsEvent.BackupExported)
                                                snackbarHostState.showSnackbar(strings.backupSuccessMessage)
                                            },
                                            onFailure = {
                                                DiagnosticsReporter.recordNonFatal("backup", it)
                                                snackbarHostState.showSnackbar(
                                                    strings.backupFailureMessage(
                                                        it.message?.let { raw -> SyncDiagnosticAdapter.localize(raw, displayLanguage) }
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }, enabled = !isBackingUp) {
                                    Text(if (isBackingUp) strings.backupRunningLabel else strings.backupButton)
                                }
                                OutlinedButton(onClick = { showRestoreConfirm = true },
                                    enabled = BackupHelper.hasBackup()) {
                                    Text(strings.restoreButton)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        // 应用只存家长密码摘要，取不到明文，所以导出时必须现问；
                                        // 本机未设家长密码时只生成恢复码单槽。
                                        if (hasPassword) {
                                            exportSecretInput = ""
                                            exportSecretError = null
                                            showExportSecretDialog = true
                                        } else {
                                            sealForExport(null)
                                        }
                                    },
                                    enabled = !isBackingUp && BackupHelper.hasBackup(),
                                ) {
                                    Text(strings.exportBackupButton)
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            isImportingBackup = true
                                            val picked = BackupHelper.pickBackupText()
                                            isImportingBackup = false
                                            val text = picked.getOrNull()
                                            when {
                                                text == null -> {
                                                    picked.exceptionOrNull()?.let {
                                                        DiagnosticsReporter.recordNonFatal("restore", it)
                                                    }
                                                    snackbarHostState.showSnackbar(
                                                        strings.restoreFailureMessage(
                                                            picked.exceptionOrNull()?.message?.let { raw ->
                                                                SyncDiagnosticAdapter.localize(raw, displayLanguage)
                                                            }
                                                        )
                                                    )
                                                }
                                                // v2 要先解锁；v1 明文直接装，装完再警告。
                                                BackupHelper.requiresSecret(text) -> {
                                                    importSecretInput = ""
                                                    importSecretError = null
                                                    pendingImportText = text
                                                }
                                                else -> installBackup(text, null)
                                            }
                                        }
                                    },
                                    enabled = !isImportingBackup,
                                ) {
                                    Text(if (isImportingBackup) strings.processingLabel else strings.importBackupButton)
                                }
                            }
                        }
                    }
                    if (showRestoreConfirm) {
                        AlertDialog(
                            onDismissRequest = { showRestoreConfirm = false },
                            title = { Text(strings.restoreDialogTitle) },
                            text = { Text(strings.restoreDialogNote) },
                            confirmButton = {
                                Button(onClick = {
                                    showRestoreConfirm = false
                                    scope.launch {
                                        val result = BackupHelper.restore()
                                        result.fold(
                                            onSuccess = {
                                                restoreCompleted = true
                                                restartApp()
                                            },
                                            onFailure = {
                                                DiagnosticsReporter.recordNonFatal("backup", it)
                                                snackbarHostState.showSnackbar(
                                                    strings.restoreFailureMessage(
                                                        it.message?.let { raw -> SyncDiagnosticAdapter.localize(raw, displayLanguage) }
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }) { Text(strings.restoreConfirmButton) }
                            },
                            dismissButton = { TextButton(onClick = { showRestoreConfirm = false }) { Text(common.cancelButton) } }
                        )
                    }
                    if (showExportSecretDialog) {
                        AlertDialog(
                            onDismissRequest = { showExportSecretDialog = false },
                            title = { Text(strings.exportSecretDialogTitle) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        strings.exportSecretDialogNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = exportSecretInput,
                                        onValueChange = { exportSecretInput = it; exportSecretError = null },
                                        label = { Text(strings.secretInputLabel) },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    exportSecretError?.let {
                                        Text(it, color = Color.Red, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            },
                            confirmButton = {
                                // 600k+100k 两次 PBKDF2 在低端机上是数秒级：进行态与禁用必须有，
                                // 否则用户只会重复把哈希塞进同一条队列。
                                Button(
                                    enabled = !isBackingUp,
                                    onClick = {
                                        if (exportSecretInput.isEmpty()) {
                                            exportSecretError = strings.secretEmptyError
                                        } else {
                                            sealForExport(exportSecretInput)
                                        }
                                    },
                                ) {
                                    if (isBackingUp) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Text(strings.passwordOkButton)
                                    }
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showExportSecretDialog = false }) { Text(common.cancelButton) }
                            },
                        )
                    }
                    pendingSealed?.let { sealed ->
                        AlertDialog(
                            onDismissRequest = { pendingSealed = null },
                            title = { Text(strings.recoveryCodeDialogTitle) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        strings.recoveryCodeDialogNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    // 按 5 字符分组显示，方便人手抄写；不提供复制按钮是刻意的——
                                    // 目的就是把恢复码留在纸上而不是剪贴板里。
                                    Text(
                                        sealed.recoveryCode.chunked(5).joinToString("-"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            },
                            confirmButton = {
                                Button(onClick = {
                                    pendingSealed = null
                                    scope.launch {
                                        BackupHelper.shareSealed(sealed).fold(
                                            onSuccess = { result ->
                                                val message = when (result) {
                                                    ShareResult.Presented -> strings.sharePresentedMessage
                                                    ShareResult.Completed -> strings.shareCompletedMessage
                                                    ShareResult.Cancelled -> strings.shareCancelledMessage
                                                    is ShareResult.Failed -> strings.shareFailedMessage(result.message)
                                                }
                                                snackbarHostState.showSnackbar(message)
                                            },
                                            onFailure = {
                                                DiagnosticsReporter.recordNonFatal("backup", it)
                                                snackbarHostState.showSnackbar(
                                                    strings.backupFailureMessage(
                                                        it.message?.let { raw ->
                                                            SyncDiagnosticAdapter.localize(raw, displayLanguage)
                                                        }
                                                    )
                                                )
                                            }
                                        )
                                    }
                                }) { Text(strings.recoveryCodeConfirmButton) }
                            },
                            dismissButton = {
                                // 取消即放弃：文件没有被分享出去，用户可以在抄好之后重来一次。
                                TextButton(onClick = { pendingSealed = null }) { Text(common.cancelButton) }
                            },
                        )
                    }
                    pendingImportText?.let { text ->
                        AlertDialog(
                            onDismissRequest = { pendingImportText = null },
                            title = { Text(strings.importSecretDialogTitle) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        strings.importSecretDialogNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = importSecretInput,
                                        onValueChange = { importSecretInput = it; importSecretError = null },
                                        label = { Text(strings.secretInputLabel) },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    importSecretError?.let {
                                        Text(it, color = Color.Red, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    enabled = !isImportingBackup,
                                    onClick = {
                                        if (importSecretInput.isEmpty()) {
                                            importSecretError = strings.secretEmptyError
                                        } else {
                                            installBackup(text, importSecretInput)
                                        }
                                    },
                                ) {
                                    if (isImportingBackup) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Text(strings.passwordOkButton)
                                    }
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingImportText = null }) { Text(common.cancelButton) }
                            },
                        )
                    }
                    if (restoreCompleted) {
                        AlertDialog(
                            onDismissRequest = {},
                            title = { Text(strings.restoreSuccessMessage) },
                            text = { Text(strings.restartAppNote) },
                            confirmButton = {},
                        )
                    }

                    // ===== 手动文件同步（JSON 导出、系统分享与手动导入）=====
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(strings.remoteControlTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                strings.remoteControlNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // 操作指引
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(strings.howToTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(strings.pushStepNote,
                                        style = MaterialTheme.typography.bodySmall)
                                    Text(strings.viewStepNote,
                                        style = MaterialTheme.typography.bodySmall)
                                    Text(strings.transportNote,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            // 操作按钮
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // 导出并分享设置：导出与分享结果分开呈现
                                FamilySyncExportShareButton(
                                    label = strings.pushSettingsButton,
                                    processingLabel = strings.processingLabel,
                                    exportedMessage = strings.settingsExportedMessage,
                                    sharePresentedMessage = strings.sharePresentedMessage,
                                    shareCompletedMessage = strings.shareCompletedMessage,
                                    shareCancelledMessage = strings.shareCancelledMessage,
                                    shareFailedMessage = strings.shareFailedMessage,
                                    exportFailedMessage = strings.exportFailedMessage,
                                    onExport = { com.hstudy.app.data.sync.FamilySyncHelper.exportControlConfig() },
                                    onShare = { path, onResult ->
                                        com.hstudy.app.data.sync.FamilySyncHelper.shareFile(
                                            path, strings.exportChooserTitle, onResult
                                        )
                                    },
                                    enabled = !isTransferring,
                                    onTransferringChange = { isTransferring = it },
                                    modifier = Modifier.weight(1f),
                                )

                                // 查看孩子进度
                                OutlinedButton(
                                    onClick = importProgress,
                                    enabled = !isTransferring,
                                    modifier = Modifier.weight(1f)
                                ) { Text(strings.viewProgressButton) }
                            }

                            // 孩子进度展示（导入后显示）
                            if (childProgress != null) {
                                val cp = childProgress!!
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        // 孩子进度卡显示的是**对方设备的数据**（导入摘要的 deviceName）：
                                        // 走注册表取词，「孩子设备」→ Child device、「家长设备」→ Parent device，
                                        // 自建设备名原样（Ruling 25：渲染侧映射，存储值不动）。
                                        // deviceNameDisplayLabel 只映射「家长设备」（下方保存回执 :333 仍用它）。
                                        Text(strings.progressCardTitle(localizedPresetText(cp.deviceName, displayLanguage)), style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                        val zone = TimeZone.currentSystemDefault()
                                        val dbSnapshotAt = Instant.fromEpochMilliseconds(cp.exportedAt).toLocalDateTime(zone)
                                        val preferencesSampledAt = Instant.fromEpochMilliseconds(cp.preferencesSampledAt).toLocalDateTime(zone)
                                        Text(
                                            strings.progressSnapshotNote(dbSnapshotAt.toString(), preferencesSampledAt.toString()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column { Text(strings.progressPointsLabel, style = MaterialTheme.typography.labelSmall)
                                                Text("${cp.totalPoints}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                                            Column { Text(strings.progressStreakLabel, style = MaterialTheme.typography.labelSmall)
                                                Text(strings.streakDaysValue(cp.streak), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                                            Column { Text(strings.progressFocusLabel, style = MaterialTheme.typography.labelSmall)
                                                Text(strings.progressFocusMinutesValue(cp.totalFocusMinutes, common.minuteLabel), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column { Text(strings.progressCheckinLabel, style = MaterialTheme.typography.labelSmall)
                                                Text(strings.completionsValue(cp.totalCompletions), style = MaterialTheme.typography.bodyMedium) }
                                            Column { Text(strings.progressMistakesLabel, style = MaterialTheme.typography.labelSmall)
                                                Text("${cp.masteredMistakes}/${cp.totalMistakes}", style = MaterialTheme.typography.bodyMedium) }
                                            Column { Text(strings.progressTodayCheckinLabel, style = MaterialTheme.typography.labelSmall)
                                                Text(strings.todayCheckinsValue(cp.todayCompletedTasks), style = MaterialTheme.typography.bodyMedium) }
                                        }
                                    }
                                }
                            }

                            // 设备名称
                            OutlinedTextField(
                                value = deviceName,
                                onValueChange = { deviceName = it },
                                label = { Text(strings.deviceNameLabel) },
                                placeholder = { Text(strings.deviceNamePlaceholder) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            TextButton(onClick = {
                                val name = deviceName.ifBlank { CanonicalParentSettingsText.DEVICE_NAME_FALLBACK }
                                scope.launch {
                                    app.userPreferences.setDeviceName(name)
                                    snackbarHostState.showSnackbar(strings.deviceNameSavedMessage(strings.deviceNameDisplayLabel(name)))
                                }
                            }) { Text(strings.saveDeviceNameButton) }
                        }
                    }

                    // ===== 语言 =====
                    // 本页既有习惯：偏好读写走 AppGraph.userPreferences（全工程唯一 DataStore 实例，
                    // 不在这里 new UserPreferences()），写入用 rememberCoroutineScope 的 scope，
                    // 读取用裸 collectAsState（对照上面的 weeklyReportEnabled）——不加 catch 与本页
                    // 其它订阅失败模式一致；App.kt 根组合才需要 catch（那里崩了等于整 app 白屏）。
                    // initial 用 AppGraph.bootstrap() 预读的快照而不是 null：null 会被
                    // appLanguageFromStorage 解析成 SYSTEM，于是「存了 en 的设备」在 DataStore 首次
                    // emission 之前看到高亮的是「跟随系统」，随后跳一次。App.kt 根组合的 initial 用的是
                    // 同一个值，两处必须一致，否则首帧文案与首帧选中项对不上。
                    // 局限同 App.kt，且**Ruling 46 之后已经不再是"会话内不回写"**：AppGraph 现在订阅
                    // appLanguage 流刷新那个快照，所以切完语言后的任何一次重建都回锚到**当前**选择。
                    // 注：本段注释用「」而不用英文双引号。理由是读代码的人：引号里的中文看起来
                    // 像一条待迁移的界面字面量，得停下来判断它归不归文案表管；「」在中文排版里
                    // 明确表示「被指称的词」而不是「要显示的话」，这个判断就不用做了。
                    // （原先写的理由是 scripts/i18n_inventory.py 会把注释里的中文数进清单——
                    //  Ruling 18 之后脚本会剥掉 // 之后的内容，那条已经成立不了了，约定本身照旧。）
                    val storedLanguage by app.userPreferences.appLanguage.collectAsState(initial = AppGraph.startupLanguage.value)
                    val currentLanguage = appLanguageFromStorage(storedLanguage)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // emoji 属于表里的文案（「🌐 语言」/「🌐 Language」），不在页面里拼接：
                            // 该页既有四个标题字面量本来就含 emoji，Task 11 按整串迁移，拼在代码里会分叉。
                            Text(strings.languageTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(strings.languageNote,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = currentLanguage == AppLanguage.SYSTEM,
                                    modifier = Modifier.minimumTouchTarget(),
                                    onClick = {
                                        scope.launch { app.userPreferences.setAppLanguage(AppLanguage.SYSTEM) }
                                    },
                                    label = { Text(strings.languageSystem) }
                                )
                                FilterChip(
                                    selected = currentLanguage == AppLanguage.ZH,
                                    modifier = Modifier.minimumTouchTarget(),
                                    onClick = {
                                        scope.launch { app.userPreferences.setAppLanguage(AppLanguage.ZH) }
                                    },
                                    label = { Text(strings.languageZh) }
                                )
                                FilterChip(
                                    selected = currentLanguage == AppLanguage.EN,
                                    modifier = Modifier.minimumTouchTarget(),
                                    onClick = {
                                        scope.launch { app.userPreferences.setAppLanguage(AppLanguage.EN) }
                                    },
                                    label = { Text(strings.languageEn) }
                                )
                            }
                        }
                    }

                    // ===== 分享使用数据（v3.2.0，spec §5：语言项下方）=====
                    val analyticsEnabled by app.userPreferences.analyticsEnabled.collectAsState(initial = false)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(strings.analyticsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Switch(
                                    checked = analyticsEnabled,
                                    onCheckedChange = { on ->
                                        scope.launch { app.userPreferences.setAnalyticsEnabled(on) }
                                    },
                                )
                            }
                            Text(strings.analyticsNote,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(strings.versionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                strings.versionValue(appVersion.name, appVersion.code),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(onClick = { showPrivacySummary = true }) {
                                Text(strings.privacySummaryTitle)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrivacySummary) {
        AlertDialog(
            onDismissRequest = { showPrivacySummary = false },
            title = { Text(strings.privacySummaryTitle) },
            text = { Text(strings.privacySummaryBody) },
            confirmButton = {
                Button(onClick = { showPrivacySummary = false }) {
                    Text(strings.privacyDialogButton)
                }
            },
        )
    }

    if (showPasswordDialog) {
        PasswordSetupDialog(
            hasExisting = hasPassword,
            onDismiss = { showPasswordDialog = false },
            onConfirm = { pwd ->
                scope.launch {
                    app.userPreferences.setParentPassword(pwd)
                    hasPassword = true
                    showPasswordDialog = false
                    snackbarHostState.showSnackbar(strings.passwordSetMessage)
                }
            }
        )
    }
}

@Composable
private fun PasswordSetupDialog(
    hasExisting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val strings = LocalStrings.current.settings
    val common = LocalStrings.current.common

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hasExisting) strings.passwordDialogEditTitle else strings.passwordDialogSetTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pwd, onValueChange = { pwd = it; error = null },
                    label = { Text(strings.newPasswordLabel) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPwd, onValueChange = { confirmPwd = it; error = null },
                    label = { Text(strings.confirmPasswordLabel) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    pwd.length < 4 -> error = strings.passwordTooShortError
                    pwd != confirmPwd -> error = strings.passwordMismatchError
                    else -> onConfirm(pwd)
                }
            }) { Text(strings.passwordOkButton) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(common.cancelButton) } }
    )
}
