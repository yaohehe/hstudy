package com.hstudy.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.hstudy.app.ui.common.LocalAppLifecycle
import com.hstudy.app.platform.NotificationRoutes
import com.hstudy.app.platform.Platform
import com.hstudy.app.ui.navigation.Screen
import com.hstudy.app.ui.navigation.rememberAppNavigator

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* 拒绝时静默降级 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNotificationIntent(intent)
        enableEdgeToEdge()

        // Android 13+ 启动时申请通知权限（日程/复习/周报提醒依赖它）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            CompositionLocalProvider(LocalAppLifecycle provides lifecycle) {
                val navigator = rememberAppNavigator(Screen.RoleSelect.route)
                BackHandler(enabled = navigator.backStack.size > 1) {
                    navigator.popBackStack()
                }
                App(navigator)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val route = intent?.getStringExtra(NotificationRoutes.EXTRA_ROUTE)
            ?.takeIf { NotificationRoutes.isAllowed(it) }
            ?: return
        Platform.pendingRoute = route
    }
}