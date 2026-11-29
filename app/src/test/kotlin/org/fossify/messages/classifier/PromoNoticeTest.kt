package org.fossify.messages.classifier

import org.fossify.messages.helpers.PromoNotice
import org.fossify.messages.helpers.PromoNotice.Mode
import org.junit.Assert.assertEquals
import org.junit.Test

class PromoNoticeTest {
    private fun mode(
        tab: String,
        hasPromo: Boolean = true,
        on: Boolean = true,
        hidden: Boolean = false,
        answered: Boolean = false,
    ) = PromoNotice.modeFor(tab, hasPromo, on, hidden, answered)

    @Test
    fun asksOnceInAllWhenThereIsAPromotion() {
        assertEquals(Mode.ASK, mode(TabsModel.ALL))
        assertEquals(Mode.NONE, mode(TabsModel.ALL, hasPromo = false))
        assertEquals(Mode.NONE, mode(TabsModel.ALL, answered = true))
    }

    @Test
    fun remindsInPromotionsOnlyWhileHidden() {
        assertEquals(Mode.REMIND, mode(TabsModel.PROMO, hidden = true, answered = true))
        assertEquals(Mode.NONE, mode(TabsModel.PROMO))
    }

    @Test
    fun staysAwayFromOtherTabsAndWhenTabsAreOff() {
        assertEquals(Mode.NONE, mode(TabsModel.PERSONAL))
        assertEquals(Mode.NONE, mode(TabsModel.ALL, on = false))
    }
}
