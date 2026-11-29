package org.fossify.messages.classifier

import org.fossify.messages.helpers.ConversationCategorizer
import org.junit.Assert.assertEquals
import org.junit.Test

class AllTabTotalTest {
    private val counts = mapOf(
        SmsCategory.PERSONAL to 2,
        SmsCategory.SERVICE to 3,
        SmsCategory.PROMO to 10,
    )

    @Test
    fun countsEverythingWhilePromotionsStayInAll() {
        assertEquals(15, ConversationCategorizer.allTabTotal(counts, hidePromo = false))
    }

    @Test
    fun leavesPromotionsOutWhenAllHidesThem() {
        assertEquals(5, ConversationCategorizer.allTabTotal(counts, hidePromo = true))
    }
}
