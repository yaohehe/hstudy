package com.hstudy.app.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hstudy.app.data.local.roomTransactionRunner
import com.hstudy.app.testutil.testDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CriticalBusinessFlowTest {
    @Test fun checkInApprovalBalanceAndRevokeStaySymmetric() = runBlocking {
        val db = testDatabase(InstrumentationRegistry.getInstrumentation().targetContext)
        try {
            val repo = PointRepository(db.pointDao(), db.pointApprovalDao(), roomTransactionRunner(db))
            val bizKey = "TASK:critical:2026-11-29"

            assertEquals(CheckInResult.CREATED, repo.checkIn(bizKey, "TASK_COMPLETE", "critical task", 5))
            assertEquals(0, db.pointDao().getTotalPoints().first())
            assertEquals(1, db.pointApprovalDao().getPendingCount().first())

            val approval = db.pointApprovalDao().getLatestByBizKey(bizKey)!!
            assertEquals(5, repo.approveAndAward(approval.id))
            assertEquals(0, repo.approveAndAward(approval.id))
            assertEquals(5, db.pointDao().getTotalPoints().first())

            repo.revokeApproval(approval.id)
            assertEquals(0, db.pointDao().getTotalPoints().first())
        } finally {
            db.close()
        }
    }
}
