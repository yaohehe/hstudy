package com.hstudy.app.data.backup

import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * P0-2：断言应用不再把整份私有数据交给系统备份。
 *
 * `allowBackup=true` 时，filesDir 里那份**未加密**的 `hstudy_backup.db` 快照与 DataStore 会一并
 * 进入云备份 / `adb backup` 恢复链路——这条外泄路径与导出信封是否加密完全无关，所以必须有独立断言：
 * 只测信封的测试全绿，也挡不住有人把这一行改回 true。
 *
 * 代价（须在发布说明里写明）：换机时系统不再自动恢复本应用数据，改由加密备份文件手动迁移。
 */
class BackupPrivacyManifestTest {
    @Test fun systemBackupIsDisabledSoPlaintextSnapshotCannotRideAlong() {
        val manifest = readManifest()
        assertTrue(
            manifest.contains("android:allowBackup=\"false\""),
            "allowBackup 必须为 false，否则未加密的备份快照会进云备份",
        )
        assertFalse(manifest.contains("android:allowBackup=\"true\""))
    }

    private fun readManifest(): String {
        val relative = "src/androidMain/AndroidManifest.xml"
        val candidates = listOf(relative, "composeApp/$relative", "../composeApp/$relative")
        return candidates.firstNotNullOfOrNull { path ->
            runCatching { FileSystem.SYSTEM.read(path.toPath()) { readUtf8() } }.getOrNull()
        } ?: error("AndroidManifest.xml not found from Gradle test working directory")
    }
}
