package com.hstudy.app.data.focus

import com.hstudy.app.platform.DeviceFeedback

class PomodoroReminderScheduler(private val feedback: DeviceFeedback) {
    fun sync(session: PomodoroSessionState?, nowMs: Long, title: String, body: String) {
        if (session == null || session.isPaused || session.isExpired(nowMs)) {
            feedback.cancelCompletionAlert()
            return
        }
        feedback.scheduleCompletionAlert(session.deadlineEpochMs(nowMs), title, body)
    }
}
