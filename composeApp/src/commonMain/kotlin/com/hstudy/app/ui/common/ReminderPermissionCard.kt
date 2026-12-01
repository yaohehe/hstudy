package com.hstudy.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hstudy.app.i18n.LocalStrings
import com.hstudy.app.platform.Platform

@Composable
fun ReminderPermissionCard() {
    val strings = LocalStrings.current.reminderPermissions
    var status by remember { mutableStateOf(Platform.reminderPermissions.status()) }
    LifecycleResumeEffect(Unit) {
        status = Platform.reminderPermissions.status()
        onPauseOrDispose { }
    }
    if (status.notificationsGranted && status.exactAlarmsGranted) return

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(strings.title, style = MaterialTheme.typography.titleMedium)
            if (!status.notificationsGranted) {
                Text(strings.notificationsDenied, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = Platform.reminderPermissions::openNotificationSettings) {
                    Text(strings.openNotificationSettings)
                }
            }
            if (!status.exactAlarmsGranted) {
                Text(strings.exactAlarmsDenied, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = Platform.reminderPermissions::openExactAlarmSettings) {
                    Text(strings.openExactAlarmSettings)
                }
            }
        }
    }
}
