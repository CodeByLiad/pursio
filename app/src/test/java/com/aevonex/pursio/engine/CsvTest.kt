package com.aevonex.pursio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CsvTest {
    @Test fun amountsAreReadAsPeopleWriteThem() {
        assertEquals(1250L, Csv.amount("12.50", "USD", Csv.HEADER))
        assertEquals(1200L, Csv.amount("12", "USD", Csv.HEADER))
        assertNull(Csv.amount("-3", "USD", Csv.HEADER))
    }

    @Test fun filesFromOlderVersionsKeepTheirValue() {
        assertEquals(1250L, Csv.amount("1250", "USD", "date,kind,amount,currency,account,category,merchant,note,source"))
    }

    @Test fun quotedCellsSurvive() {
        val cells = Csv.cells("2027-01-01,expense,5," + Csv.quote("=A1, \"x\""))
        assertEquals("=A1, \"x\"", Csv.unquoteFormula(cells[3]))
    }
}

class CsvHeaderTest {
    @Test fun anOlderFileResavedByASpreadsheetKeepsItsValue() {
        assertEquals(1250L, Csv.amount("1250", "USD", "\"date\",\"kind\",\"amount\",\"currency\",\"account\",\"category\",\"merchant\""))
    }
}
