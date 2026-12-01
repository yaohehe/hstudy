package com.hstudy.app.i18n

data class ReminderPermissionStrings(
    val title: String,
    val notificationsDenied: String,
    val exactAlarmsDenied: String,
    val openNotificationSettings: String,
    val openExactAlarmSettings: String,
)

val ReminderPermissionStringsZh = ReminderPermissionStrings(
    title = "提醒权限",
    notificationsDenied = "通知未开启，提醒可能无法显示。",
    exactAlarmsDenied = "精确闹钟未授权，提醒可能延迟。",
    openNotificationSettings = "打开通知设置",
    openExactAlarmSettings = "打开闹钟设置",
)

val ReminderPermissionStringsEn = ReminderPermissionStrings(
    title = "Reminder permissions",
    notificationsDenied = "Notifications are off, so reminders may not appear.",
    exactAlarmsDenied = "Exact alarms are not allowed, so reminders may be delayed.",
    openNotificationSettings = "Open notification settings",
    openExactAlarmSettings = "Open alarm settings",
)
