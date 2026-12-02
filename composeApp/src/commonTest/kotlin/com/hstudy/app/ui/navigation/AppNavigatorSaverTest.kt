package com.hstudy.app.ui.navigation

import androidx.compose.runtime.saveable.SaverScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppNavigatorSaverTest {
    @Test fun savesAndRestoresOrderedStack() {
        val navigator = AppNavigator(Screen.RoleSelect.route)
        navigator.navigate(Screen.ParentHome.route)
        navigator.navigate(Screen.ParentTaskManage.route)

        val saved = with(AppNavigatorSaver) { with(SaverScope { true }) { save(navigator) } }
        val restored = requireNotNull(saved).let(AppNavigatorSaver::restore)

        assertEquals(
            listOf(Screen.RoleSelect.route, Screen.ParentHome.route, Screen.ParentTaskManage.route),
            restored?.backStack,
        )
        assertEquals(Screen.ParentTaskManage.route, restored?.currentRoute)
    }

    @Test fun singleTopDoesNotDuplicateCurrentRoute() {
        val navigator = AppNavigator(Screen.RoleSelect.route)
        navigator.navigateSingleTop(Screen.ParentHome.route)
        navigator.navigateSingleTop(Screen.ParentHome.route)

        val saved = with(AppNavigatorSaver) { with(SaverScope { true }) { save(navigator) } }
        val restored = requireNotNull(saved).let(AppNavigatorSaver::restore)

        assertEquals(listOf(Screen.RoleSelect.route, Screen.ParentHome.route), restored?.backStack)
    }

    @Test fun clearStackRestoresOnlyNewRoot() {
        val navigator = AppNavigator(Screen.RoleSelect.route)
        navigator.navigate(Screen.ParentHome.route)
        navigator.navigateAndClearStack(Screen.ChildHome.route)

        val saved = with(AppNavigatorSaver) { with(SaverScope { true }) { save(navigator) } }
        val restored = requireNotNull(saved).let(AppNavigatorSaver::restore)

        assertEquals(listOf(Screen.ChildHome.route), restored?.backStack)
        assertFalse(requireNotNull(restored).popBackStack())
    }

    @Test fun emptySavedStackIsRejected() {
        assertNull(AppNavigatorSaver.restore(emptyList()))
    }

    @Test fun restoredNavigatorKeepsPopSemantics() {
        val navigator = AppNavigator(Screen.RoleSelect.route)
        navigator.navigate(Screen.ParentHome.route)
        navigator.navigate(Screen.ParentTaskManage.route)
        val saved = with(AppNavigatorSaver) { with(SaverScope { true }) { save(navigator) } }
        val restored = requireNotNull(saved).let(AppNavigatorSaver::restore)

        assertTrue(requireNotNull(restored).popBackStack(Screen.ParentHome.route, inclusive = false))
        assertEquals(listOf(Screen.RoleSelect.route, Screen.ParentHome.route), restored.backStack)
    }
}
