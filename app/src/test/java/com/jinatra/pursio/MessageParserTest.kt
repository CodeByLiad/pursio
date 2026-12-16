package com.jinatra.pursio

import com.jinatra.pursio.engine.MessageParser
import org.junit.Assert.*
import org.junit.Test

class MessageParserTest {
    private fun p(s: String) = MessageParser.parse(s)

    @Test fun usdCardSpend() {
        val r = p("Card ending 1234 spent $12.50 at Corner Cafe on 15-Dec. Avail bal $1,200.00")!!
        assertEquals(1250L, r.amountMinor); assertEquals("USD", r.currency); assertFalse(r.credit)
        assertEquals("Corner Cafe", r.merchant); assertTrue(r.confidence >= MessageParser.CONFIDENT)
    }
    @Test fun bangladeshTaka() {
        val r = p("You have paid Tk 450.00 to Pathao. TrxID 8F3K2. Balance Tk 3,120.50")!!
        assertEquals(45000L, r.amountMinor); assertEquals("BDT", r.currency); assertFalse(r.credit); assertEquals("Pathao", r.merchant)
    }
    @Test fun indiaUpiRupees() {
        val r = p("Rs.1,250.00 debited from A/c XX1234 to Fresh Mart via UPI. Ref 12345")!!
        assertEquals(125000L, r.amountMinor); assertEquals("INR", r.currency); assertFalse(r.credit)
    }
    @Test fun creditIsIncome() {
        val r = p("Salary of £2,400.00 credited to your account from Acme Ltd.")!!
        assertEquals(240000L, r.amountMinor); assertTrue(r.credit); assertEquals("GBP", r.currency)
    }
    @Test fun merchantSkipsYourAccount() {
        val r = p("Salary of £2,400.00 credited to your account from Acme Ltd.")!!
        assertEquals("Acme Ltd", r.merchant)
    }
    @Test fun amountAfterCode() {
        val r = p("Payment of 25.00 EUR at Lidl on card")!!
        assertEquals(2500L, r.amountMinor); assertEquals("EUR", r.currency)
    }
    @Test fun otpIsDropped() { assertNull(p("Your OTP is 482913. Do not share it. Purchase of $20 pending")) }
    @Test fun promoIsDropped() { assertNull(p("Get 20% off at Pizza Place today! Use code SAVE")) }
    @Test fun balanceIsNotTheAmount() {
        val r = p("Spent $8.40 at Bookshop. Available balance: $991.60")!!
        assertEquals(840L, r.amountMinor)
    }
    @Test fun noDirectionIsLowConfidence() {
        val r = p("Total $14.00 Ref 55")
        assertTrue(r == null || r.confidence < MessageParser.CONFIDENT)
    }
    @Test fun yenHasNoMinorUnits() { assertEquals(1500L, p("Paid ¥1,500 at Ramen Shop")!!.amountMinor) }
    @Test fun categoryGuess() {
        assertEquals("c-food", MessageParser.guessCategory("Corner Cafe")); assertEquals("c-trans", MessageParser.guessCategory("Metro Rail"))
        assertNull(MessageParser.guessCategory("Zzz"))
    }
    @Test fun chatWithAmountButNoPaymentWordsIsIgnored() { assertNull(MessageParser.parse("hey can you lend me \$5 for lunch tomorrow")) }
    @Test fun creditCardChargeIsAnExpense() { assertFalse(p("Your credit card was charged \$50.00 at Shell")!!.credit) }
    @Test fun paymentReceivedIsIncome() { assertTrue(p("Payment received \$50.00 from Sam")!!.credit) }
    @Test fun europeanFormatIsNotTruncated() { val r = p("Card spent EUR 1.234,56 at Rewe"); assertTrue(r == null || r.amountMinor != 123L) }
}
