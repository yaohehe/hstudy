package com.hstudy.app.ui.child

import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChildHomeLifecycleSourceTest {
    @Test fun childHomeUsesLifecycleCollectionAndDateKeyedEffects() {
        val source = readSource()
        assertFalse(source.contains(".collectAsState("))
        assertTrue(source.contains("collectAsStateWithAppLifecycle("))
        assertTrue(source.contains("rememberAppDate(clock)"))
        assertTrue(source.contains("LaunchedEffect(today)"))
    }

    private fun readSource(): String {
        val relative = "src/commonMain/kotlin/com/hstudy/app/ui/child/ChildHomeScreen.kt"
        val candidates = listOf(relative, "composeApp/$relative", "../composeApp/$relative")
        return candidates.firstNotNullOfOrNull { path ->
            runCatching { FileSystem.SYSTEM.read(path.toPath()) { readUtf8() } }.getOrNull()
        } ?: error("ChildHomeScreen.kt not found")
    }
}
