package org.fossify.messages.classifier

import org.fossify.messages.helpers.CalendarType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarTypeTest {
    @Test
    fun autoFollowsTheLanguage() {
        assertTrue(CalendarType.isJalali(CalendarType.AUTO, languageIsPersian = true))
        assertFalse(CalendarType.isJalali(CalendarType.AUTO, languageIsPersian = false))
    }

    @Test
    fun anExplicitChoiceWinsOverTheLanguage() {
        assertTrue(CalendarType.isJalali(CalendarType.JALALI, languageIsPersian = false))
        assertFalse(CalendarType.isJalali(CalendarType.GREGORIAN, languageIsPersian = true))
    }
}
