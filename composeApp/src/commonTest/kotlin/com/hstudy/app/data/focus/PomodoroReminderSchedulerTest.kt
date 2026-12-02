package com.hstudy.app.data.focus

import com.hstudy.app.i18n.CanonicalFocusText
import com.hstudy.app.platform.DeviceFeedback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PomodoroReminderSchedulerTest {
    private val feedback = RecordingFeedback()
    private val scheduler = PomodoroReminderScheduler(feedback)

    @Test fun activeSessionSchedulesAtDeadline() {
        val session = PomodoroSessionState.startFocus(1_000L, 25, CanonicalFocusText.TARGET_FREE_STUDY)
        scheduler.sync(session, nowMs = 2_000L, title = "Focus", body = "Keep going")

        assertEquals(listOf(1_501_000L), feedback.scheduledAt)
    }

    @Test fun pausedSessionCancelsReminder() {
        val session = PomodoroSessionState.startFocus(1_000L, 25, CanonicalFocusText.TARGET_FREE_STUDY).paused(2_000L)
        scheduler.sync(session, nowMs = 3_000L, title = "Focus", body = "Keep going")

        assertTrue(feedback.cancelled)
    }

    @Test fun expiredSessionCancelsReminder() {
        val session = PomodoroSessionState.startFocus(0L, 1, CanonicalFocusText.TARGET_FREE_STUDY)
        scheduler.sync(session, nowMs = 60_001L, title = "Focus", body = "Keep going")

        assertTrue(feedback.cancelled)
    }

    @Test fun nullSessionCancelsReminder() {
        scheduler.sync(null, nowMs = 0L, title = "Focus", body = "Keep going")

        assertTrue(feedback.cancelled)
    }

    private class RecordingFeedback : DeviceFeedback {
        val scheduledAt = mutableListOf<Long>()
        var cancelled = false
        override fun vibrate(durationMs: Long) = Unit
        override fun playAlarm() = Unit
        override fun showRunningNotification(title: String, text: String, progressPercent: Int) = Unit
        override fun cancelRunningNotification() = Unit
        override fun scheduleCompletionAlert(atMillis: Long, title: String, body: String) {
            scheduledAt += atMillis
        }
        override fun cancelCompletionAlert() {
            cancelled = true
        }
    }
}
