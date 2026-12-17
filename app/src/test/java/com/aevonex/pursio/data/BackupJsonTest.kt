package com.aevonex.pursio.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupJsonTest {
    @Test fun instalmentSurvivesBackupRoundTrip() {
        val plan = InstalmentE(id = "i1", kind = "dps", name = "Savings DPS", amountMinor = 5000, months = 12, paid = 3, dayOfMonth = 10, rateBp = 700, startAt = 1_700_000_000_000)
        val json = BackupJson.toJson(listOf(plan), InstalmentE::class.java)
        val back = BackupJson.fromJson(json, InstalmentE::class.java)
        assertEquals(listOf<Any>(plan), back)
    }
}
