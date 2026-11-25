package org.fossify.messages.classifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFoldTest {

    @Test
    fun digitsOfAllScriptsMatch() {
        assertTrue(TextNormalizer.foldedContains("کد شما 123 است", "۱۲۳"))
        assertTrue(TextNormalizer.foldedContains("کد شما ۱۲۳ است", "123"))
        assertTrue(TextNormalizer.foldedContains("کد شما ١٢٣ است", "۱۲۳"))
    }

    @Test
    fun arabicAndPersianLettersMatch() {
        assertTrue(TextNormalizer.foldedContains("كتاب علي", "کتاب علی"))
        assertTrue(TextNormalizer.foldedContains("کتاب علی", "كتاب علي"))
        assertTrue(TextNormalizer.foldedContains("أحمد", "احمد"))
    }

    @Test
    fun zwnjMatchesSpace() {
        assertTrue(TextNormalizer.foldedContains("می‌خواهم", "می خواهم"))
    }

    @Test
    fun latinIgnoresCase() {
        assertTrue(TextNormalizer.foldedContains("Hello World", "hello"))
    }

    @Test
    fun noFalseMatches() {
        assertFalse(TextNormalizer.foldedContains("کد شما 123 است", "124"))
    }

    @Test
    fun foldKeepsLengthSoMatchesCanBeHighlighted() {
        val text = "كد ۱۲۳ و ۱۲۳"
        assertEquals(text.length, TextNormalizer.fold(text).length)
        assertEquals(listOf(3..5, 9..11), TextNormalizer.findRanges(text, "123"))
    }

    @Test
    fun blankQueryFindsNothing() {
        assertTrue(TextNormalizer.findRanges("abc", "  ").isEmpty())
    }
}
