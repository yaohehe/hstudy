package com.hstudy.app

import com.hstudy.app.platform.NotificationRoutes
import com.hstudy.app.ui.navigation.Screen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The deep-link hand-off only navigates when the offer's role equals the role of the route the
 * user is standing on. Two tables decide that: [NotificationRoutes.roleFor] for the offer and
 * [roleOfRoute] for the current route. They must agree, or an offer is silently dropped.
 */
class PendingRouteRoleTest {
    @Test
    fun everyAllowedDeepLinkImpliesTheRoleOfItsOwnRoute() {
        listOf(NotificationRoutes.SCHEDULE, NotificationRoutes.REVIEW, NotificationRoutes.WEEKLY_REPORT)
            .forEach { route ->
                assertEquals(NotificationRoutes.roleFor(route), roleOfRoute(route), route)
            }
    }

    @Test
    fun roleRoutesResolveToTheirRoleIncludingParameterisedOnes() {
        assertEquals("parent", roleOfRoute(Screen.ParentHome.route))
        assertEquals("parent", roleOfRoute(Screen.ParentWeeklyReport.route))
        assertEquals("parent", roleOfRoute(Screen.ParentTaskEdit.createRoute(7L)))
        assertEquals("child", roleOfRoute(Screen.ChildHome.route))
        assertEquals("child", roleOfRoute(Screen.ChildMistakeDetail.createRoute(3L)))
    }

    @Test
    fun gatesAndRoleAgnosticScreensResolveToNoRole() {
        assertNull(roleOfRoute(Screen.RoleSelect.route))
        assertNull(roleOfRoute(Screen.PhotoViewer.createRoute("photos/a.png")))
    }
}
