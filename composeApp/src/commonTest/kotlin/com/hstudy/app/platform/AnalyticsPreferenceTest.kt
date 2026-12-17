package com.hstudy.app.platform

import com.hstudy.app.data.preferences.UserPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AnalyticsPreferenceTest {
    // 目录与 LanguagePreferenceTest 相同：DataStore 是进程内单例（顶层 by lazy），
    // 换目录名不会换实例，反而让"产物落在哪"的注释失真；共用同一测试目录。
    @AfterTest
    fun cleanup() {
        Platform.init(filesDir = "build/test-i18n-prefs", cacheDir = "build/test-i18n-prefs")
    }

    @Test
    fun defaultsToDisabledAndPersistsToggle() = runTest {
        Platform.init(filesDir = "build/test-i18n-prefs", cacheDir = "build/test-i18n-prefs")
        val prefs = UserPreferences()
        // The DataStore instance and its file outlive a single test, so a leftover toggle from the
        // previous run used to satisfy the first assertion regardless of the fallback: the old
        // `assertTrue` here passed while `?: true` and `?: false` behaved identically under it.
        // Removing the key is what makes the default observable.
        prefs.clearAnalyticsEnabled()
        assertFalse(prefs.analyticsEnabled.first())
        // The in-app privacy copy and both release notes say reporting starts only after the parent
        // turns 「分享使用数据」 on. With a default of true that statement was false, because
        // AppGraph.bootstrap() collects this flow and calls setAnalyticsCollectionEnabled(true) on
        // the first emission — the manifest's firebase_analytics_collection_enabled=false only held
        // until that coroutine ran.
        prefs.setAnalyticsEnabled(true)
        assertEquals(true, prefs.analyticsEnabled.first())
        prefs.clearAnalyticsEnabled()
        assertFalse(prefs.analyticsEnabled.first())
    }
}
