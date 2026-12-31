package com.aevonex.pursio.engine

import com.aevonex.pursio.data.TxnE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagsTest {
    private val names = listOf("Food", "Transport", "Shopping", "Health")

    @Test fun offersNothingUntilTyped() = assertNull(suggestTag("  ", names))

    @Test fun offersStartOfName() = assertEquals("Food", suggestTag("f", names))

    @Test fun offersCloseSpelling() {
        assertEquals("Food", suggestTag("Fod", names))
        assertEquals("Transport", suggestTag("Trasnport", names))
        assertEquals("Health", suggestTag("helth", names))
    }

    @Test fun leavesNewNamesAlone() = assertNull(suggestTag("Pets", names))

    private fun tx(id: String = "a", kind: String = "expense", note: String = "", source: String = "manual") =
        TxnE(id = id, accountId = "c", kind = kind, amountMinor = 100, categoryId = null, merchant = "", note = note, occurredAt = 0, source = source)

    @Test fun billsAndRepeatingCostsAreFixed() {
        assertTrue(isFixedCost(tx(id = "fix:1")))
        assertTrue(isFixedCost(tx(note = "Bill")))
        assertTrue(isFixedCost(tx(note = "Instalment 2 of 12")))
        assertTrue(isFixedCost(tx(source = "recurring")))
    }

    @Test fun everydaySpendingAndIncomeAreNot() {
        assertFalse(isFixedCost(tx()))
        assertFalse(isFixedCost(tx(kind = "income", source = "recurring")))
    }
}
