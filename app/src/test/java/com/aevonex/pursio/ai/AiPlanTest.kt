package com.aevonex.pursio.ai

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AiPlanTest {
    private val data = AiData("USD", LocalDate.of(2027, 1, 1))
    private fun item(json: String) = JSONObject(json)
    private fun block(vararg items: String) = "Here is a plan.\n<pursio-actions>[${items.joinToString(",")}]</pursio-actions>"

    private val office = """"per":"day","days":["sun","mon","tue","wed","thu"]"""
    private val wholeMonth = block(
        """{"type":"currency","code":"BDT"}""",
        """{"type":"repeat","kind":"income","name":"Salary","amount":30000}""",
        """{"type":"tag_budget","tag":"Transport","amount":105,$office}""",
        """{"type":"tag_budget","tag":"Food","amount":130,$office}""",
        """{"type":"emi","name":"Mobile phone","amount":5800,"remaining":106000}""",
        """{"type":"emi","name":"Bank loan","amount":"5,404.67","months":6}""",
    )

    @Test fun officeDaysAreCountedByTheApp() {
        val jan = YearMonth.of(2027, 1)
        val a = item("""{"type":"tag_budget","tag":"Transport","amount":105,$office}""")
        assertEquals(21, AiActions.timesIn(jan, AiActions.days(a)))
        assertEquals(220500L, AiActions.monthly(a, "BDT", jan))
    }

    @Test fun theAppAddsUpTheMonth() {
        val s = AiActions.summary(AiActions.parse(wholeMonth), data)!!
        assertEquals(3000000L, s.income)
        assertEquals(1120467L, s.fixed)
        assertEquals(493500L, s.everyday)
        assertEquals(1386033L, s.left)
    }

    @Test fun whatIsLeftOnAnInstalmentGivesTheMonths() {
        val a = item("""{"type":"emi","name":"Phone","amount":5800,"remaining":106000}""")
        assertEquals(19, AiActions.months(a, "BDT"))
        assertTrue(AiActions.title(a, data, "BDT").contains("last payment"))
    }

    @Test fun aBudgetIsAddedToTagBudgets() {
        val items = AiActions.parse(AiActions.normalize(wholeMonth))
        assertEquals("budget", AiActions.type(items.last()))
        assertEquals(7, items.size)
        assertTrue(AiActions.rank(items.last()) > AiActions.rank(items[2]))
        assertEquals("BDT", AiActions.currencyAfter(items, "USD"))
    }

    @Test fun aCutOffListKeepsWhatArrivedAndSaysSo() {
        val cut = "Here.\n<pursio-actions>[{\"type\":\"budget\",\"amount\":5},{\"type\":\"bill\",\"na" + AiClient.TRUNCATED
        assertEquals(1, AiActions.parse(cut).size)
        assertTrue(AiActions.incomplete(cut))
        assertTrue(AiActions.visible(cut).contains("cut off"))
        assertTrue(AiActions.visible(AiActions.normalize(cut)).contains("cut off"))
    }

    @Test fun fencesTrailingCommasAndBracesInTextDoNotBreakIt() {
        val messy = "Ok\n```json\n<pursio-actions>\n```json\n[{\"type\":\"tag\",\"name\":\"a } b\",},\n{oops},\n{\"type\":\"budget\",\"amount\":5},]\n```\n</pursio-actions>\n```"
        assertEquals(2, AiActions.parse(messy).size)
    }

    @Test fun unusableItemsAreReportedBack() {
        val bad = block("""{"type":"bill","name":"Net"}""", """{"type":"fly"}""")
        assertEquals(2, AiActions.problems(bad, "BDT").size)
        assertEquals(1, AiActions.problems("x <pursio-actions>[{oops", "BDT").size)
        assertTrue(AiActions.problems(wholeMonth, "USD").isEmpty())
    }

    @Test fun markDoneSurvivesAWarningAfterTheList() {
        val m = AiActions.normalize("Here.\n<pursio-actions>[{\"type\":\"budget\",\"amount\":5}" + AiClient.TRUNCATED)
        val done = AiActions.markDone(m, 0)
        assertTrue(AiActions.isDone(AiActions.parse(done)[0]))
        assertTrue(done.contains(AiActions.INCOMPLETE))
    }

    private fun receipt(total: Int) = block("""{"type":"receipt","shop":"Shwapno","total":$total,"lines":[{"name":"Rice","amount":500,"tag":"Groceries"},{"name":"Oil","amount":300,"tag":"groceries"},{"name":"Soap","amount":100,"tag":"Shopping"}]}""")

    @Test fun aReceiptBecomesOneExpensePerTag() {
        val out = AiActions.normalize(receipt(945), "BDT")
        val items = AiActions.parse(out)
        assertEquals(listOf("845.00", "100.00"), items.map { it.getString("amount") })
        assertEquals("Rice, Oil", items[0].getString("note"))
        assertTrue(AiActions.visible(out).contains("difference"))
    }

    @Test fun aMisreadReceiptKeepsTheTotal() {
        val items = AiActions.parse(AiActions.normalize(receipt(2000), "BDT"))
        assertEquals(1, items.size)
        assertEquals("2000.00", items[0].getString("amount"))
    }

    @Test fun aPictureIsSentInEachServiceShape() {
        val m = ChatMsg(true, "Add this", "abc")
        assertTrue(AiClient.content(m, false).toString().contains("jpeg;base64,abc"))
        assertTrue(AiClient.content(m, true).toString().contains("\"data\":\"abc\""))
        assertEquals("Add this", AiClient.content(m.copy(image = null), false))
    }

    @Test fun theModelIsNeverGivenTransactions() {
        val d = data.copy(txns = listOf(com.aevonex.pursio.data.TxnE(accountId = "a", kind = "expense", amountMinor = 987654, categoryId = null, merchant = "SecretShop", occurredAt = 0)))
        assertFalse(d.forModel().contains("SecretShop"))
    }
}
