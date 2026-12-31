package com.aevonex.pursio

import com.aevonex.pursio.data.TxnE
import com.aevonex.pursio.engine.GoalStamps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalStampsTest {
    private fun t(kind: String, amount: Long, at: Long) = TxnE(accountId = "a", kind = kind, amountMinor = amount, categoryId = null, merchant = "m", occurredAt = at)

    @Test fun idNamesItsGoal() {
        assertEquals("g-laptop", GoalStamps.goalId(GoalStamps.newTxnId("g-laptop")))
        assertNull(GoalStamps.goalId("sp-123"))
    }

    @Test fun movedIsPaidInLessTakenBack() = assertEquals(700L, GoalStamps.moved(listOf(t("transfer_out", 1000, 0), t("transfer_in", 300, 0))))

    @Test fun oneStampPerDayAndNoneForTakingBack() {
        val day = 86_400_000L
        assertEquals(2, GoalStamps.days(listOf(t("transfer_out", 1, 10 * day + 1000), t("transfer_out", 1, 10 * day + 2000), t("transfer_out", 1, 12 * day), t("transfer_in", 1, 20 * day))).size)
    }

    @Test fun neverShowsFullEarly() {
        assertEquals(99, GoalStamps.percent(59_999, 60_000))
        assertEquals(100, GoalStamps.percent(60_000, 60_000))
    }

    @Test fun cheersOnlyWhenCrossingTheTarget() {
        assertTrue(GoalStamps.reaches(50, 100, 100))
        assertFalse(GoalStamps.reaches(100, 120, 100))
        assertFalse(GoalStamps.reaches(10, 90, 100))
    }
}
