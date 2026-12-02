# HStudy v3.3.4 Stability Remediation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. User authorization overrides the default commit workflow: this plan must be executed without commits.

**Goal:** Deliver a verified, uncommitted v3.3.4 remediation candidate that fixes P0/P1 stability, accessibility, backup, lifecycle, observability, and release-evidence gaps from the v3.3.3 review.

**Architecture:** Work risk-first in one isolated worktree. Each defect receives a failing test before implementation, then targeted and regression verification. Android instrumentation and real SQLite/files are required for platform/data evidence; Firebase Test Lab supplements device coverage. The final handoff stops before commit, push, PR, merge, tag, Release, or deployment.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, Room KMP, BundledSQLiteDriver, DataStore, AndroidX Test, Compose UI Test, Firebase Crashlytics/Performance, R8, GitHub Actions, Python verification scripts.

**Spec:** `docs/superpowers/specs/2026-11-29-hstudy-v334-stability-remediation-design.md`

> **Execution status (2026-11-29):** Tasks 1–19 have local implementation and static/unit evidence; Task 20 device/Test Lab/iOS/mapping-upload checks remain `ENVIRONMENT_BLOCKED`; Task 21 candidate and handoff are prepared. No shared-state operation has been executed. The step checkboxes below are retained as the original audit checklist; authoritative per-item status is `.verify-v334/evidence-ledger.md`.

## Global Constraints

- Baseline is `305d49c969cc811dc7be35167647fcd0f544df70` (`v3.3.3`).
- Work only in `D:/game/hstudy-1/.worktrees/remediation-v334-stability` on `remediation/v334-stability`.
- Do not commit, push, create a PR, merge, tag, publish a GitHub Release, or deploy the website.
- Target version is `3.3.4` / `30304`; update all four version locations together.
- Every production change requires a failing test first; a compile error is not a valid RED.
- Real SQLite/files are mandatory for database, migration, backup, and restore evidence.
- Android platform claims require instrumentation or a real device; Robo success is not a business assertion.
- iOS/macOS runtime unavailable on Windows is `ENVIRONMENT_BLOCKED`, never “passed”.
- Crashlytics and Performance reuse the existing usage-data preference and must not collect child PII, task text, mistake text, URIs, file paths, or backup content.
- All new user-facing copy goes through the existing Strings registry and i18n gates.
- Do not modify the root worktree, the released feature worktree, or existing untracked evidence.
- Evidence lives under `.verify-v334/`; old RED evidence is never overwritten by GREEN evidence.
- Export `ANDROID_HOME="C:/Users/xuany/AppData/Local/Android/Sdk"` before every Gradle command in this Windows worktree.

---

### Task 1: Establish the v3.3.4 baseline, ledger, and version stamps

**Files:**
- Create: `.verify-v334/evidence-ledger.md`
- Create: `.verify-v334/baseline/`
- Modify: `composeApp/build.gradle.kts:94-95`
- Modify: `iosApp/Info.plist:19-22`
- Modify: `iosApp/iosApp.xcodeproj/project.pbxproj:222,235,253,266`
- Modify: `version_history.md:1-23`

**Interfaces:**
- Consumes: approved spec and v3.3.3 review reports.
- Produces: version `3.3.4/30304`, baseline evidence directory, and R-01–R-13 ledger rows.

- [x] **Step 1: Create the evidence ledger**

Create `.verify-v334/evidence-ledger.md` with this table and no omitted rows:

```markdown
# v3.3.4 evidence ledger

| ID | Priority | State | RED evidence | Root cause/fix | GREEN evidence | Residual |
|---|---|---|---|---|---|---|
| R-01 | P0 | PENDING | | | | |
| R-02 | P0 | PENDING | | | | |
| R-03 | P1 | PENDING | | | | |
| R-04 | P1 | PENDING | | | | |
| R-05 | P0 | PENDING | | | | |
| R-06 | P1 | PENDING | | | | |
| R-07 | P1 | PENDING | | | | |
| R-08 | P1 | PENDING | | | | |
| R-09 | P1 | PENDING | | | | |
| R-10 | P1 | PENDING | | | | |
| R-11 | P1 | PENDING | | | | |
| R-12 | P1 | PENDING | | | | |
| R-13 | P2 | PENDING | | | | |
```

- [x] **Step 2: Run and save the baseline unit/static gates**

Run each command from the remediation worktree and save stdout, stderr, and exit code under `.verify-v334/baseline/`:

```bash
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
export ANDROID_HOME="C:/Users/xuany/AppData/Local/Android/Sdk"
export GRADLE_USER_HOME="D:/gradle-home"
./gradlew :composeApp:testDebugUnitTest --rerun-tasks --console=plain
python scripts/analytics_call_sites.py
python scripts/i18n_storage_boundary.py
python scripts/i18n_template_diff.py
python scripts/i18n_template_diff.py --branch
python scripts/tests/no_duplicate_approval_api.py
```

Expected: baseline is green; any failure is recorded as a baseline blocker before product edits.

- [x] **Step 3: Update the four version locations**

Set Android to:

```kotlin
versionCode = 30304
versionName = "3.3.4"
```

Set `iosApp/Info.plist` and both Xcode configurations to `3.3.4/30304`. Add a top `version_history.md` entry marked “整改候选，未发布” and list deferred v3.4.0 navigation work.

- [x] **Step 4: Verify version consistency**

Run:

```bash
python scripts/check_release_version.py --tag v3.3.4
python scripts/tests/check_release_version_selftest.py
```

Expected: exit 0 and all four locations agree.

- [x] **Step 5: Record the baseline without committing**

Run `git status --short` and save the output to `.verify-v334/baseline/git-status.txt`. Do not run `git add` or `git commit`.

---

### Task 2: Persist and restore the AppNavigator back stack

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/navigation/AppNavigator.kt`
- Create: `composeApp/src/commonTest/kotlin/com/hstudy/app/ui/navigation/AppNavigatorSaverTest.kt`
- Modify: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/navigation/AndroidBackAndDeepLinkTest.kt`

**Interfaces:**
- Consumes: existing `AppNavigator` methods and `Screen` routes.
- Produces: `internal object AppNavigatorSaver : Saver<AppNavigator, List<String>>` and `rememberAppNavigator(startRoute)` restoration.

- [ ] **Step 1: Write the failing Saver contract test**

Create `AppNavigatorSaverTest.kt`:

```kotlin
class AppNavigatorSaverTest {
    @Test fun savesAndRestoresOrderedStack() {
        val navigator = AppNavigator(Screen.RoleSelect.route)
        navigator.navigate(Screen.ParentHome.route)
        navigator.navigate(Screen.ParentTaskManage.route)
        val saved = with(AppNavigatorSaver) { with(SaverScope { true }) { save(navigator) } }
        val restored = requireNotNull(saved).let { AppNavigatorSaver.restore(it) }
        assertEquals(listOf(Screen.RoleSelect.route, Screen.ParentHome.route, Screen.ParentTaskManage.route), restored?.backStack)
    }

    @Test fun invalidSavedStackFallsBackToNull() {
        assertNull(AppNavigatorSaver.restore(emptyList()))
    }
}
```

- [ ] **Step 2: Run the test and verify RED**

```bash
./gradlew :composeApp:testDebugUnitTest --tests "com.hstudy.app.ui.navigation.AppNavigatorSaverTest" --rerun-tasks
```

Expected: compilation fails because `AppNavigatorSaver` does not exist.

- [ ] **Step 3: Implement the Saver**

Replace the plain `remember` with:

```kotlin
internal object AppNavigatorSaver : Saver<AppNavigator, List<String>> {
    override fun SaverScope.save(value: AppNavigator): List<String> = value.backStack.toList()
    override fun restore(value: List<String>): AppNavigator? {
        if (value.isEmpty()) return null
        return AppNavigator(value.first()).apply { value.drop(1).forEach(::navigate) }
    }
}

@Composable
fun rememberAppNavigator(startRoute: String): AppNavigator =
    rememberSaveable(startRoute, saver = AppNavigatorSaver) { AppNavigator(startRoute) }
```

- [ ] **Step 4: Extend Activity recreation coverage**

Add a test that launches `MainActivity`, navigates three screens deep, calls `ActivityScenario.recreate()`, and asserts the same `navigator.currentRoute` and back-stack depth through a test-only semantics tag on the root content.

- [ ] **Step 5: Run GREEN**

```bash
./gradlew :composeApp:testDebugUnitTest --tests "com.hstudy.app.ui.navigation.AppNavigatorSaverTest" --rerun-tasks
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.ui.navigation.AndroidBackAndDeepLinkTest
```

Expected: both pass; recreation preserves the stack.

---

### Task 3: Add a persistent Android file-request store

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/hstudy/app/platform/FileRequestStore.kt`
- Create: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/AndroidFileRequestStore.kt`
- Create: `composeApp/src/commonTest/kotlin/com/hstudy/app/platform/FileRequestStoreTest.kt`

**Interfaces:**
- Consumes: Android `Context`, app-private files, Kotlin coroutines `Flow`.
- Produces: `AndroidFileRequestStore.create(kind): FileRequest`, `complete(id, text)`, `fail(id, message)`, `observe(id): Flow<String?>`, `cleanupExpired(nowMillis)`.

- [x] **Step 1: Write failing store tests**

Cover exactly-once completion, duplicate completion ignored, failure result, process-recreation read from disk, TTL cleanup, and atomic temp-file rename.

- [x] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.platform.AndroidFileRequestStoreTest
```

Expected: class does not exist.

- [x] **Step 3: Implement the store**

Use one JSON file per request under `filesDir/file_requests/`. Write results through a unique `.tmp` file and `renameTo`. Keep an in-memory `MutableStateFlow` map for same-process observers; `observe` first reads disk so a new process can recover an existing result. Delete request/result after consumption or after 24 hours.

- [x] **Step 4: Run GREEN**

Run the same instrumentation class. Expected: all tests pass and no temporary files remain.

---

### Task 4: Make camera results process-death safe

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/platform/Platform.kt`
- Modify: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/AndroidCameraLauncher.kt`
- Modify: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/CameraCaptureActivity.kt`
- Modify: `composeApp/src/iosMain/kotlin/com/hstudy/app/platform/IosCameraLauncher.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/proof/ChildProofCaptureScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/mistake/ChildMistakeAddScreen.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/platform/AndroidCameraLauncherProcessDeathTest.kt`

**Interfaces:**
- Consumes: `AndroidFileRequestStore`.
- Produces: `CameraLauncher.takePhoto(): String`, `CameraLauncher.observePhotoResult(requestId): Flow<String?>`.

- [ ] **Step 1: Write the failing process-death test**

Launch `ChildProofCaptureScreen`, tap the camera action with a fake camera intent, recreate the Activity/process, and assert the returned photo path is delivered exactly once. Add permission-denial and cancellation cases.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.platform.AndroidCameraLauncherProcessDeathTest
```

Expected: current static callback path loses the result after recreation.

- [ ] **Step 3: Change the common camera contract**

```kotlin
interface CameraLauncher {
    fun takePhoto(): String
    fun observePhotoResult(requestId: String): Flow<String?>
}
```

Update `NoopCameraLauncher`, iOS, and test fakes. iOS may use an in-memory map for this release but must implement the same signature.

- [ ] **Step 4: Implement Android persistent delivery**

`AndroidCameraLauncher` creates a request, passes `EXTRA_REQUEST_ID`, and returns the ID. `CameraCaptureActivity` reads the ID, writes the final path through `AndroidFileRequestStore.complete`, and never uses a companion callback. Permission denial, cancel, empty file, and exceptions call `fail` or complete with `null`.

- [ ] **Step 5: Update both camera screens**

Save the request ID with `rememberSaveable`; collect `observePhotoResult(requestId)` in `LaunchedEffect`; set `photoPath` once and clear the ID after consumption.

- [ ] **Step 6: Run GREEN**

Run the process-death instrumentation class and both affected Compose tests. Expected: result survives recreation and duplicate callbacks do not repeat state changes.

---

### Task 5: Make file-picker results process-death safe

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/platform/Platform.kt`
- Modify: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/AndroidFileSharer.kt`
- Modify: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/FilePickerActivity.kt`
- Modify: `composeApp/src/iosMain/kotlin/com/hstudy/app/platform/IosFileSharer.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/BackupHelper.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildHomeScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/platform/AndroidFileSharerProcessDeathTest.kt`
- Modify: `composeApp/src/androidTest/kotlin/com/hstudy/app/data/sync/FamilySyncSafetyTest.kt`
- Modify: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/settings/FamilyShareResultTest.kt`

**Interfaces:**
- Consumes: `AndroidFileRequestStore`.
- Produces: `FileSharer.pickTextFile(): String`, `FileSharer.observePickedText(requestId): Flow<String?>`.

- [ ] **Step 1: Write failing process-death tests**

Cover JSON selection, cancellation, invalid UTF-8, duplicate callback, recreation, and temporary-file cleanup.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.platform.AndroidFileSharerProcessDeathTest
```

Expected: current static callback path fails after recreation.

- [ ] **Step 3: Change the common file-picker contract**

```kotlin
interface FileSharer {
    fun pickTextFile(): String
    fun observePickedText(requestId: String): Flow<String?>
}
```

Keep `shareTextFile` unchanged. Update `NoopFileSharer`, iOS, and test fakes.

- [ ] **Step 4: Implement Android persistent delivery**

`FilePickerActivity` copies selected bytes into the request store and completes by request ID. It must not retain the URI as the only result because URI permission may not survive process death.

- [ ] **Step 5: Update all three call sites**

`BackupHelper.importBackup`, `ChildHomeScreen` sync import, and `ParentSettingsScreen` import save the request ID with `rememberSaveable` where applicable and consume the observable result once.

- [ ] **Step 6: Run GREEN**

Run the process-death class plus `FamilyShareResultTest` and backup tests. Expected: all pass.

---

### Task 6: Remove USE_EXACT_ALARM and add permission recovery UI

**Files:**
- Modify: `composeApp/src/androidMain/AndroidManifest.xml`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/platform/Platform.kt`
- Create: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/AndroidReminderPermissionController.kt`
- Modify: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/AndroidNotificationScheduler.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/schedule/ParentScheduleManageScreen.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/platform/ExactAlarmPermissionTest.kt`

**Interfaces:**
- Produces: `ReminderPermissionStatus(notificationsGranted, exactAlarmsGranted)`, `ReminderPermissionController.status()`, `openNotificationSettings()`, `openExactAlarmSettings()`.

- [ ] **Step 1: Write failing manifest/permission tests**

Assert `USE_EXACT_ALARM` is absent, `SCHEDULE_EXACT_ALARM` remains, denied exact-alarm permission uses inexact scheduling, and settings intents target the current app.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.platform.ExactAlarmPermissionTest
```

Expected: manifest assertion fails.

- [ ] **Step 3: Implement permission state and UI**

Add the controller to `Platform.init`. Show a warning row in Settings and Schedule when notifications or exact alarms are unavailable; clicking opens the relevant system settings. Keep `AndroidNotificationScheduler`’s existing `SecurityException` fallback and add a test that it is selected.

- [ ] **Step 4: Run GREEN**

Run `ExactAlarmPermissionTest`, `NotificationSchedulerTest`, and `TaskDeleteReminderTest`. Expected: all pass.

---

### Task 7: Fix weekly-report Monday anchoring

**Files:**
- Create: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/WeeklyReportWeekStart.kt`
- Modify: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/WeeklyReportReceiver.kt`
- Create: `composeApp/src/androidUnitTest/kotlin/com/hstudy/app/platform/WeeklyReportWeekStartTest.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/platform/WeeklyReportReceiverTest.kt`

**Interfaces:**
- Produces: `fun weeklyReportWeekStart(calendar: Calendar, locale: Locale): Long`.

- [ ] **Step 1: Write failing locale tests**

```kotlin
@Test fun sundayInUsStartsAtCurrentMonday() {
    val calendar = Calendar.getInstance(Locale.US).apply {
        set(2026, Calendar.NOVEMBER, 29, 20, 0, 0)
    }
    val expected = Calendar.getInstance(Locale.US).apply {
        set(2026, Calendar.NOVEMBER, 23, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    assertEquals(expected, weeklyReportWeekStart(calendar, Locale.US))
}
```

Add China, Monday input, month boundary, and year boundary cases.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:testDebugUnitTest --tests "com.hstudy.app.platform.WeeklyReportWeekStartTest" --rerun-tasks
```

Expected: `weeklyReportWeekStart` is missing.

- [ ] **Step 3: Implement and wire the helper**

```kotlin
fun weeklyReportWeekStart(calendar: Calendar, locale: Locale): Long {
    calendar.firstDayOfWeek = Calendar.MONDAY
    calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
}
```

Use it in `WeeklyReportReceiver`; keep a receiver test that verifies `pendingResult.finish()` and rescheduling still run.

- [ ] **Step 4: Run GREEN**

Run the common test and receiver instrumentation. Expected: all pass.

---

### Task 8: Schedule a one-shot Pomodoro completion alert

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/platform/DeviceFeedback.kt`
- Modify: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/AndroidDeviceFeedback.kt`
- Modify: `composeApp/src/iosMain/kotlin/com/hstudy/app/platform/IosDeviceFeedback.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/common/PomodoroTimer.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/platform/PomodoroReminderSchedulingTest.kt`
- Modify: `composeApp/src/commonTest/kotlin/com/hstudy/app/platform/ReminderNotificationIdsTest.kt`

**Interfaces:**
- Produces: `DeviceFeedback.scheduleCompletionAlert(atMillis, title, body)`, `DeviceFeedback.cancelCompletionAlert()`.

- [ ] **Step 1: Write failing scheduling tests**

Assert start schedules one alarm at the session deadline, pause cancels, resume reschedules, stop/skip/replacement cancels the previous request, expiry cancels once, and the completion notification ID does not collide with review ID 2001.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.platform.PomodoroReminderSchedulingTest
```

Expected: methods do not exist.

- [ ] **Step 3: Implement platform methods**

Add default no-op methods to `DeviceFeedback`. Android uses `AlarmManager.setExactAndAllowWhileIdle` when permitted and `setAndAllowWhileIdle` otherwise, with a dedicated `PendingIntent` and notification ID `2003`. iOS uses one local notification with a stable identifier.

- [ ] **Step 4: Wire Pomodoro lifecycle**

Schedule after a focus session is started/resumed and the deadline is known. Cancel on pause, stop, session replacement, focus expiry, break start, and composable disposal. Do not schedule during breathing before a session exists.

- [ ] **Step 5: Run GREEN**

Run the scheduling test, `PomodoroSessionStateTest`, `PomodoroFocusSettlementTest`, and `PomodoroStaleSnapshotTest`. Expected: all pass.

---

### Task 9: Add assertion-bearing P0 business instrumentation

**Files:**
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/data/repository/CriticalBusinessFlowTest.kt`
- Modify: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/navigation/AndroidBackAndDeepLinkTest.kt`
- Modify: `composeApp/src/androidTest/kotlin/com/hstudy/app/security/ParentPasswordSecurityTest.kt`

**Interfaces:**
- Consumes: real Room/DataStore test utilities and existing repositories.
- Produces: executable proof for password gate, check-in→approval→balance, duplicate approval, revoke symmetry, and navigation depth.

- [ ] **Step 1: Write failing end-to-end repository test**

Use `testDatabase(context)` and `testDataStore(context, name)`. Assign a task, check in once, assert one pending approval and unchanged balance, approve once, assert balance increases exactly once, approve again, assert no second credit, revoke, assert symmetric debit.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.data.repository.CriticalBusinessFlowTest
```

Expected: test runs against current code; any missing assertion or duplicate path is a real RED.

- [ ] **Step 3: Extend password and navigation tests**

Add wrong-password denial, correct-password entry, recreation while the password dialog is open, and three-level Back behavior. Do not replace existing deep-link tests.

- [ ] **Step 4: Run GREEN**

Run `CriticalBusinessFlowTest`, `AndroidBackAndDeepLinkTest`, and `ParentPasswordSecurityTest`. Expected: all pass.

---

### Task 10: Expose backup export/import and block iOS after restore

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/data/backup/BackupHelper.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/parent/ParentSettingsBackupUiTest.kt`
- Modify: `composeApp/src/androidTest/kotlin/com/hstudy/app/data/backup/BackupFailureSafetyTest.kt`

**Interfaces:**
- Produces: `suspend fun shareBackup(): Result<ShareResult>` and `BackupUiState` states `Idle`, `Exporting`, `ImportReady`, `Restoring`, `RestoreCompleted`, `Error(message)`.

- [ ] **Step 1: Write failing UI/API tests**

Assert export invokes `shareTextFile` and surfaces `Presented/Failed`; import validates and stages without touching the live DB; confirmation is required before restore; invalid import leaves the live DB unchanged; `RestoreCompleted` cannot be dismissed on iOS.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.ui.parent.ParentSettingsBackupUiTest
```

Expected: export/import controls and `Result<ShareResult>` API are missing.

- [ ] **Step 3: Implement the API and two-stage UI**

Change `shareBackup()` to return `Result<ShareResult>` and remove silent failure. Add export button. Import first calls `importBackup(text)`, shows a confirmation summarizing that the current database will be replaced, then calls `restore()` only after confirmation. On success show the persistent iOS restart overlay; Android may show a success Snackbar.

- [ ] **Step 4: Add bilingual copy through the registry**

Add keys to the existing settings Strings table for export, import, invalid file, confirm restore, restore success, and manual restart. Run the i18n gates.

- [ ] **Step 5: Run GREEN**

Run `ParentSettingsBackupUiTest`, `BackupFailureSafetyTest`, and all backup validator tests. Expected: all pass.

---

### Task 11: Checkpoint WAL before migration safety backup

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/data/local/MigrationSafetyHelper.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/data/local/MigrationWalCheckpointTest.kt`

**Interfaces:**
- Consumes: `BundledSQLiteDriver`, existing `Platform` paths.
- Produces: `internal fun checkpointBeforeBackup(dbPath: String): Boolean`.

- [ ] **Step 1: Write failing real-WAL tests**

Create a real SQLite database in WAL mode with uncheckpointed rows. Assert backup includes the rows. Inject checkpoint failure and assert no backup file is copied and a diagnostic is logged.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.data.local.MigrationWalCheckpointTest
```

Expected: current copy misses uncheckpointed WAL rows.

- [ ] **Step 3: Implement checkpoint-before-copy**

Open the database with `BundledSQLiteDriver`, execute `PRAGMA wal_checkpoint(TRUNCATE)`, verify the returned busy flag is 0, close, then copy the main DB. If checkpoint fails, skip the copy and retain the existing database untouched.

- [ ] **Step 4: Run GREEN**

Run `MigrationWalCheckpointTest` and `PhysicalMigrationChainTest`. Expected: all pass.

---

### Task 12: Fix theme contrast, typography, and touch targets

**Files:**
- Create: `composeApp/src/commonTest/kotlin/com/hstudy/app/ui/theme/ColorContrastTest.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/Color.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/Type.kt`
- Create: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/common/MinimumTouchTarget.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/theme/ThemeAccessibilityTest.kt`

**Interfaces:**
- Produces: `Modifier.minimumTouchTarget()` and `warningEmphasis` token with at least 4.5:1 contrast on `surfaceContainerHigh`.

- [ ] **Step 1: Write failing contrast/type tests**

Assert `warningEmphasis` on `#ECE6E3` is at least 4.5:1 and `headlineLarge >= headlineMedium >= headlineSmall >= titleLarge` in font size.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:testDebugUnitTest --tests "com.hstudy.app.ui.theme.ColorContrastTest" --rerun-tasks
```

Expected: current `#CF9B34` ratio is 2.0253:1 and the type order is inverted.

- [ ] **Step 3: Implement theme fixes**

Add `warningEmphasis = Color(0xFF8C5700)` for light theme and an accessible dark-theme counterpart. Replace the located hardcoded `#CF9B34` use with the token. Set `headlineMedium = 22.sp` and `headlineSmall = 20.sp`, preserving line heights.

- [ ] **Step 4: Add and apply minimum touch targets**

```kotlin
fun Modifier.minimumTouchTarget(): Modifier = sizeIn(minWidth = 48.dp, minHeight = 48.dp)
```

Apply to the controls identified by the accessibility baseline; add a semantics test that all actionable nodes in the tested screens are at least 48dp.

- [ ] **Step 5: Run GREEN**

Run `ColorContrastTest`, `ThemeAccessibilityTest`, and screenshot tests. Expected: all pass.

---

### Task 13: Add chart semantics and reduced-motion support

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/theme/ReduceMotion.kt`
- Create: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/AndroidReduceMotion.kt`
- Create: `composeApp/src/iosMain/kotlin/com/hstudy/app/platform/IosReduceMotion.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/role/RoleSelectScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/common/PomodoroTimer.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/common/VisualEffects.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/common/ChartSemanticsTest.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/role/RoleSelectAccessibilityTest.kt`

**Interfaces:**
- Produces: `LocalReduceMotion`, `expect fun platformReduceMotionEnabled(): Boolean`, Canvas `contentDescription` and progress `progressBarRangeInfo`.

- [ ] **Step 1: Write failing semantics tests**

Assert Pomodoro Canvas exposes remaining/total time and phase; dashboard chart exposes a trend summary; RoleSelect has no infinite animation when reduce-motion is forced on.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.ui.common.ChartSemanticsTest
```

Expected: semantics are absent.

- [ ] **Step 3: Implement reduce-motion**

Android reads `Settings.Global.ANIMATOR_DURATION_SCALE == 0f`; iOS reads `UIAccessibility.isReduceMotionEnabled` through the existing Swift bridge pattern. Provide the value through `LocalReduceMotion`. Infinite animations become static when true.

- [ ] **Step 4: Add Canvas semantics**

Pomodoro ring: `stateDescription = phase`, `contentDescription = remaining/total`, `progressBarRangeInfo = 0f..1f`, `progress = progress`. Dashboard/LearningTree: a localized text summary of values, not a null decorative label.

- [ ] **Step 5: Run GREEN**

Run both instrumentation classes and existing Compose UI tests. Expected: all pass.

---

### Task 14: Fix lifecycle collection, list keys, and ChildHome midnight refresh

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildHomeScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildPointsScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/child/ChildRewardStoreScreen.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentPointsScreen.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/child/ChildListsLifecycleTest.kt`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/child/ChildHomeMidnightRefreshTest.kt`

**Interfaces:**
- Consumes: existing `androidx-lifecycle-runtime-compose` dependency and `rememberAppDate`.
- Produces: lifecycle-aware collection and stable item keys.

- [ ] **Step 1: Write failing lifecycle/midnight tests**

Use `FixedAppClock`, manual Compose clock, and a recording collector. Assert ChildHome date changes at midnight without recreation, date-keyed Flows refresh, lists preserve item state after insertion/reorder, and collection stops when lifecycle is below STARTED.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.ui.child.ChildHomeMidnightRefreshTest
```

Expected: direct `getTodayString()` and `LaunchedEffect(Unit)` do not refresh.

- [ ] **Step 3: Implement collection/date fixes**

Replace UI `collectAsState()` with `collectAsStateWithLifecycle()`. In ChildHome use `val today = rememberAppDate()`, key date-dependent Flows with `remember(today)`, and key streak/penalty/weekly effects with `today`.

- [ ] **Step 4: Add stable keys**

Use `items(records, key = { it.id })` for point records, reward rows, exchanges, and parent point records. For chunked reward rows use the first reward ID plus row position only if the row contents are stable.

- [ ] **Step 5: Run GREEN**

Run both new classes, `MidnightRefreshTest`, and `ListFlowBenchmarkTest`. Expected: all pass.

---

### Task 15: Clean up Settings transparency and version information

**Files:**
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/ui/parent/ParentSettingsScreen.kt`
- Modify: existing Settings Strings registry files
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/ui/settings/SettingsTransparencyTest.kt`

**Interfaces:**
- Produces: version row, privacy summary entry, and no `partialTranslationNote` in English.

- [ ] **Step 1: Write failing UI assertions**

Assert English mode does not show the partial-translation note, version row shows `3.3.4 (30304)`, and privacy summary opens a local explanatory screen or dialog.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.ui.settings.SettingsTransparencyTest
```

Expected: current note/version/privacy entry are missing or stale.

- [ ] **Step 3: Implement copy and UI**

Remove the stale note. Add version and privacy summary using existing Strings patterns. Do not add a network privacy URL.

- [ ] **Step 4: Run GREEN**

Run the new test and all i18n gates. Expected: all pass.

---

### Task 16: Add a privacy-gated DiagnosticsReporter contract

**Files:**
- Create: `composeApp/src/commonMain/kotlin/com/hstudy/app/platform/Diagnostics.kt`
- Create: `composeApp/src/commonMain/kotlin/com/hstudy/app/platform/DiagnosticsReporter.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/platform/Platform.kt`
- Modify: `composeApp/src/commonMain/kotlin/com/hstudy/app/AppGraph.kt`
- Create: `composeApp/src/commonTest/kotlin/com/hstudy/app/platform/DiagnosticsReporterTest.kt`

**Interfaces:**
- Produces: `Diagnostics`, `DiagnosticsTrace`, `NoopDiagnostics`, `DiagnosticsReporter.setEnabled`, `recordNonFatal(tag, error)`, `startTrace(name)`.

- [ ] **Step 1: Write failing privacy/sanitization tests**

Use a fake `Diagnostics`. Assert disabled state never calls the platform, re-enable does not replay events, only allowlisted tags are accepted, messages/URIs/paths are removed, and only `com.hstudy.app` stack frames are retained.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:testDebugUnitTest --tests "com.hstudy.app.platform.DiagnosticsReporterTest" --rerun-tasks
```

Expected: classes do not exist.

- [ ] **Step 3: Implement the common layer**

```kotlin
interface Diagnostics {
    fun setEnabled(enabled: Boolean)
    fun recordNonFatal(tag: String, error: Throwable)
    fun startTrace(name: String): DiagnosticsTrace?
}
interface DiagnosticsTrace { fun stop() }
```

`DiagnosticsReporter` mirrors `AnalyticsReporter` gating and sanitizes before delegation. Allowed tags: `migration`, `backup`, `restore`, `sync`, `startup`, `ui`. Allowed traces: `app_start`, `child_home`, `task_list`, `backup_restore`.

- [ ] **Step 4: Wire the existing preference**

Add `Platform.diagnostics` and pass it through `Platform.init`. In `AppGraph.bootstrap`, collect the same `analyticsEnabled` flow and call `DiagnosticsReporter.setEnabled`.

- [ ] **Step 5: Run GREEN**

Run the new test and existing Analytics privacy tests. Expected: all pass.

---

### Task 17: Implement Android/iOS Crashlytics and Performance bridges

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `build.gradle.kts`
- Modify: `settings.gradle.kts`
- Modify: `composeApp/build.gradle.kts`
- Create: `composeApp/src/androidMain/kotlin/com/hstudy/app/platform/AndroidDiagnostics.kt`
- Create: `iosApp/FirebaseDiagnosticsBridge.swift`
- Modify: `iosApp/iosApp.swift`
- Modify: `iosApp/iosApp.xcodeproj/project.pbxproj`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/platform/AndroidDiagnosticsPrivacyTest.kt`

**Interfaces:**
- Consumes: `Diagnostics` from Task 16.
- Produces: Android and iOS `Diagnostics` implementations wired into `Platform.init`.

- [ ] **Step 1: Write failing Android privacy test**

Assert disabled mode does not initialize Firebase Crashlytics/Performance, enabled mode records a sanitized nonfatal, and a forced SDK init failure does not crash startup.

- [ ] **Step 2: Run RED**

```bash
./gradlew :composeApp:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.hstudy.app.platform.AndroidDiagnosticsPrivacyTest
```

Expected: implementation is missing.

- [ ] **Step 3: Add compatible Firebase dependencies**

Use Firebase BoM `33.7.0`, Crashlytics Gradle plugin `3.0.7`, and BoM-managed `firebase-crashlytics` / `firebase-perf`. Keep Analytics on the same BoM. If the Crashlytics plugin marker fails on runners, add the same `useModule` workaround already used for KSP/google-services.

- [ ] **Step 4: Implement Android bridge**

`AndroidDiagnostics` calls `FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled`, `FirebasePerformance.getInstance().isPerformanceCollectionEnabled`, `recordException`, and `newTrace`. All calls are `runCatching`; failure falls back to no-op/log.

- [ ] **Step 5: Implement iOS bridge**

Add `FirebaseCrashlytics` and `FirebasePerformance` products to the existing `firebase-ios-sdk` package. Implement the Kotlin `Diagnostics` protocol in Swift, configure collection only after the usage-data preference is known, and pass the bridge to `doInitIosPlatform`.

- [ ] **Step 6: Run GREEN**

Run the privacy test, Android build, and all three iOS compile tasks on macOS CI when available. On Windows record iOS compile as `ENVIRONMENT_BLOCKED` until CI runs.

---

### Task 18: Enable R8 and prove release-mode regressions

**Files:**
- Create: `composeApp/proguard-rules.pro`
- Modify: `composeApp/build.gradle.kts`
- Create: `scripts/tests/r8_release_config_selftest.py`
- Create: `composeApp/src/androidTest/kotlin/com/hstudy/app/release/R8ReleaseSmokeTest.kt`
- Modify: `.github/workflows/release.yml`

**Interfaces:**
- Consumes: Crashlytics mapping upload and existing serialization/Room models.
- Produces: minified Release APK and `mapping.txt`.

- [ ] **Step 1: Write failing release-config and APK checks**

Create `scripts/tests/r8_release_config_selftest.py` to assert `isMinifyEnabled = true`, `isShrinkResources = true`, and the ProGuard file exists. Create `R8ReleaseSmokeTest.kt` to assert the installed Release APK contains Room/sqlite native lib, FileProvider, camera/file-picker activities, and all receivers.

- [ ] **Step 2: Run RED**

```bash
python scripts/tests/r8_release_config_selftest.py
./gradlew :composeApp:assembleRelease :composeApp:lintVitalRelease --rerun-tasks
```

Expected: current Release is not minified.

- [ ] **Step 3: Add minimal keep rules and enable R8**

Keep Room generated classes, kotlinx.serialization generated serializers, `DbBackupEnvelope`, Firebase model classes, and Kotlin/Native bridge classes. Do not use a blanket `-keep class com.hstudy.app.**`.

- [ ] **Step 4: Add mapping upload**

Configure the Crashlytics Gradle plugin to upload `mapping.txt`; add a release workflow step that verifies the file exists and records its SHA-256.

- [ ] **Step 5: Run release regression**

Build and install the Release APK on a device/emulator. Run backup export/import, family sync JSON, Room migration, notification deep link, camera, and signer-lineage checks against the minified build. Save results under `.verify-v334/r8/`.

---

### Task 19: Strengthen Test Lab evidence and secret-scan release gates

**Files:**
- Create: `scripts/validate_test_lab_evidence.py`
- Create: `scripts/tests/validate_test_lab_evidence_selftest.py`
- Create: `scripts/scan_secrets.py`
- Create: `scripts/tests/scan_secrets_selftest.py`
- Modify: `.github/workflows/release.yml`
- Create: `docs/release/test-lab-evidence-v334.json`

**Interfaces:**
- Consumes: actual Test Lab matrix result and built APK hash.
- Produces: validated evidence manifest and full-history secret-scan gate.

- [ ] **Step 1: Write failing validator self-tests**

The manifest schema is shown with synthetic self-test values only; the release manifest must contain the real matrix and APK hash:

```json
{
  "commit": "305d49c969cc811dc7be35167647fcd0f544df70",
  "apkSha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "matrixUrl": "https://console.firebase.google.com/project/hstudy-ad3f2/testlab/matrix/matrix-0123456789abcdef",
  "result": "success",
  "device": "Pixel 5",
  "apiLevel": 30,
  "locale": "en_US",
  "executedAt": "2026-11-29T00:00:00Z"
}
```

Tests reject missing fields, non-HTTPS URL, failed result, mismatched commit, and mismatched APK hash.

- [ ] **Step 2: Run RED**

```bash
python scripts/tests/validate_test_lab_evidence_selftest.py
python scripts/tests/scan_secrets_selftest.py
```

Expected: scripts do not exist.

- [ ] **Step 3: Implement validators**

`validate_test_lab_evidence.py` accepts `--manifest`, `--commit`, `--apk`, and exits nonzero on mismatch. `scan_secrets.py` streams every Git blob through `git cat-file --batch-all-objects --batch`, counts blobs independently, probes token regexes with synthetic values, and prints only pattern/path/SHA.

- [ ] **Step 4: Wire release workflow**

The Android release job outputs APK SHA-256. The publish job runs both validators, requires the manifest commit to equal `github.sha`, and fails before publishing if either gate is red.

- [ ] **Step 5: Run GREEN**

Run both self-tests and `python scripts/validate_test_lab_evidence.py --help`. Expected: exit 0.

---

### Task 20: Run the full local/device/Test Lab retest matrix

**Files:**
- Modify: `.verify-v334/evidence-ledger.md`
- Create: `.verify-v334/regression/`
- Create: `.verify-v334/testlab/`
- Create: `docs/acceptance-v334-stability-remediation.md`

**Interfaces:**
- Consumes: Tasks 2–19.
- Produces: final R-01–R-13 verdicts, test reports, matrix artifacts, and acceptance report.

- [ ] **Step 1: Run the complete local gate set**

Save each command’s output and exit code:

```bash
./gradlew :composeApp:testDebugUnitTest --rerun-tasks --console=plain
./gradlew :composeApp:assembleDebug --console=plain
./gradlew :composeApp:assembleDebugAndroidTest --console=plain
./gradlew :composeApp:connectedDebugAndroidTest --console=plain
./gradlew :composeApp:lintDebug --console=plain
./gradlew :composeApp:lintVitalRelease --console=plain
./gradlew :composeApp:assembleRelease --console=plain
python scripts/analytics_call_sites.py
python scripts/i18n_storage_boundary.py
python scripts/tests/i18n_storage_boundary_selftest.py
python scripts/i18n_template_diff.py
python scripts/i18n_template_diff.py --branch
PYTHONIOENCODING=utf-8 python scripts/tests/i18n_template_diff_selftest.py
python scripts/tests/no_duplicate_approval_api.py
python scripts/tests/no_duplicate_approval_api_selftest.py
python scripts/check_release_version.py --tag v3.3.4
python scripts/tests/check_release_version_selftest.py
python scripts/tests/validate_test_lab_evidence_selftest.py
python scripts/tests/scan_secrets_selftest.py
```

Expected: all exit 0; no skipped critical instrumentation.

- [ ] **Step 2: Run Firebase Test Lab matrices**

Using the authenticated Firebase console:

1. Pixel 5 / API 30 / en-US / portrait Robo with the v3.3.4 APK.
2. Pixel 5 / API 30 app+instrumentation with matching APKs.
3. Pixel / API 34 dark mode and 1.5x font scale.
4. Process-death and permission-denial instrumentation matrix.

Record actual Orchestrator connection from logcat. Save actions, crawlscript, logcat, XML, screenshots, matrix IDs, and APK hashes under `.verify-v334/testlab/`.

- [ ] **Step 3: Run macOS/iOS checks when authorized**

On macOS CI run all three iOS compile targets, framework link, simulator build, and liveness smoke. Until then mark iOS runtime `ENVIRONMENT_BLOCKED`.

- [ ] **Step 4: Adjudicate every ledger row**

Each R-01–R-13 row must become `CONFIRMED`, `NOT_REPRODUCED`, `ENVIRONMENT_BLOCKED`, or `NOT_A_DEFECT` with evidence. No `PENDING` row may remain.

- [ ] **Step 5: Write and review the acceptance report**

Include RED/GREEN artifacts, test counts, device matrices, R8 results, privacy tests, backup/migration evidence, iOS limitations, and residual risks. Run a whole-change review against the spec before handoff.

---

### Task 21: Prepare the release candidate and stop at the authorization gate

**Files:**
- Create: `.verify-v334/release/`
- Create: `docs/release-v334.md`
- Modify: `version_history.md`
- Modify: `README.md` only if version/status references require it

**Interfaces:**
- Consumes: green acceptance report and all retest evidence.
- Produces: uncommitted v3.3.4 release-candidate package and exact proposed shared-state sequence.

- [ ] **Step 1: Build and inspect the release APK**

```bash
./gradlew :composeApp:assembleRelease
```

Record file name, size, SHA-256, `aapt dump badging`, `apksigner verify --print-certs`, manifest components/permissions, and mapping hash. If local signing variables are absent, record `ENVIRONMENT_BLOCKED` for local signing and verify the unsigned R8 APK only.

- [ ] **Step 2: Verify version and permissions**

Assert `3.3.4/30304`, no `USE_EXACT_ALARM`, retained `SCHEDULE_EXACT_ALARM`, non-exported helper activities/receivers, and FileProvider authority.

- [ ] **Step 3: Write release notes**

Create `docs/release-v334.md` grouped by stability, backup, accessibility, observability, R8, tests, and known limitations. Explicitly defer NavigationBar/ChildHome redesign to v3.4.0.

- [ ] **Step 4: Produce the final handoff manifest**

Create `.verify-v334/release/handoff.md` containing changed files, diff statistics, hashes, evidence paths, environment blockers, and the proposed sequence: commit → push → PR → dual CI → merge → tag → GitHub Release → optional website deployment.

- [ ] **Step 5: Stop**

Do not run any shared-state command. Report that the candidate is ready for review and ask for exact authorization before commit/push/release.
