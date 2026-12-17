package com.jinatra.pursio.ai

import org.junit.Assert.*
import org.junit.Test

class AiActionsTest {
    private val reply = "Here is a plan.\n<pursio-actions>[{\"type\":\"repeat\",\"kind\":\"income\",\"name\":\"Salary\",\"amount\":30000,\"day\":1},{\"type\":\"bill\",\"name\":\"Gym\",\"amount\":1000,\"day\":5}]</pursio-actions>"

    @Test fun hidesTheBlockFromTheReader() = assertEquals("Here is a plan.", AiActions.visible(reply))
    @Test fun readsEveryItem() = assertEquals(2, AiActions.parse(reply).size)
    @Test fun brokenJsonGivesNothing() = assertTrue(AiActions.parse("x <pursio-actions>[{oops</pursio-actions>").isEmpty())
    @Test fun missingBlockGivesNothing() = assertTrue(AiActions.parse("Just text").isEmpty())
    @Test fun markDoneFlagsOnlyThatItem() {
        val m = AiActions.markDone(reply, 0)
        val items = AiActions.parse(m)
        assertTrue(AiActions.isDone(items[0])); assertFalse(AiActions.isDone(items[1]))
        assertEquals("Here is a plan.", AiActions.visible(m))
    }
    @Test fun amountsAreCheckedAndConverted() {
        assertEquals(3000000L, AiActions.minor(30000.0, "USD"))
        assertNull(AiActions.minor(-5.0, "USD")); assertNull(AiActions.minor(0.0, "USD")); assertNull(AiActions.minor(5e12, "USD"))
        assertEquals(1050L, AiActions.minor(10.5, "USD"))
    }
    @Test fun capsTheNumberOfItems() {
        val many = "<pursio-actions>[" + (1..40).joinToString(",") { "{\"type\":\"budget\",\"amount\":1}" } + "]</pursio-actions>"
        assertEquals(15, AiActions.parse(many).size)
    }
}
