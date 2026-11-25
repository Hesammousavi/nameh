package org.fossify.messages.helpers

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SenderDirectoryTest {

    @Before
    fun load() {
        SenderDirectory.install(
            SenderDirectory.parse(
                """
                {"version": 3, "future": true, "senders": [
                  {"id": "98300099001", "name": "بانک نمونه", "en": "Sample Bank"},
                  {"id": "ExampleShop", "name": "فروشگاه نمونه"}
                ]}
                """.trimIndent()
            )
        )
    }

    @After
    fun clear() = SenderDirectory.install(SenderDirectory.Data())

    @Test
    fun matchesNumberWithDifferentPrefixes() {
        assertEquals("بانک نمونه", SenderDirectory.nameFor("+98300099001", "fa"))
        assertEquals("بانک نمونه", SenderDirectory.nameFor("0098300099001", "fa"))
        assertTrue(SenderDirectory.contains("98300099001"))
    }

    @Test
    fun matchesAlphanumericIdIgnoringCase() {
        assertEquals("فروشگاه نمونه", SenderDirectory.nameFor("exampleshop", "fa"))
    }

    @Test
    fun usesLatinNameOutsidePersianAndFallsBackToPersian() {
        assertEquals("Sample Bank", SenderDirectory.nameFor("98300099001", "en"))
        assertEquals("فروشگاه نمونه", SenderDirectory.nameFor("ExampleShop", "en"))
    }

    @Test
    fun unknownSenderHasNoName() {
        assertNull(SenderDirectory.nameFor("98300099999", "fa"))
        assertFalse(SenderDirectory.contains("09121234567"))
    }

    @Test
    fun readsVersionAndIgnoresUnknownFields() {
        assertEquals(3, SenderDirectory.version)
    }
}
