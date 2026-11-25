package org.fossify.messages.classifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkSafetyTest {

    private fun risks(url: String) = LinkSafety.assessUrl(url)?.risks.orEmpty()

    @Test
    fun ordinaryLinksAreNotFlagged() {
        assertNull(LinkSafety.assessUrl("https://example.ir/page?id=3"))
        assertNull(LinkSafety.assessUrl("https://www.digikala.com/product"))
        assertNull(LinkSafety.assessUrl("https://bankmellat.ir/login"))
        assertTrue(LinkSafety.assess("جلسه فردا ساعت 10 است").isEmpty())
    }

    @Test
    fun shortenersAreFlagged() {
        assertEquals(listOf(LinkRisk.SHORTENER), risks("https://bit.ly/3abcDe"))
        assertEquals(listOf(LinkRisk.SHORTENER), risks("cutt.ly/xyz1"))
    }

    @Test
    fun rawIpAndOddExtensionAreFlagged() {
        assertTrue(LinkRisk.IP_ADDRESS in risks("http://185.10.20.30/pay"))
        assertTrue(LinkRisk.ODD_EXTENSION in risks("https://pay-now.xyz/a"))
    }

    @Test
    fun hiddenHostAfterAtSignIsFlagged() {
        val finding = LinkSafety.assessUrl("https://bankmellat.ir@evil-site.top/login") ?: error("not flagged")
        assertTrue(LinkRisk.HIDDEN_HOST in finding.risks)
        assertEquals("evil-site.top", finding.host)
    }

    @Test
    fun punycodeAndLongAddressesAreFlagged() {
        assertTrue(LinkRisk.LOOKALIKE_CHARACTERS in risks("https://xn--mellat-9ya.com"))
        assertTrue(LinkRisk.LONG_ADDRESS in risks("https://a.b.c.d.example.com/x"))
    }

    @Test
    fun brandNameThatIsNotTheSitesOwnNameIsFlagged() {
        assertTrue(LinkRisk.BRAND_LOOKALIKE in risks("https://melli.secure-login.com"))
        assertTrue(LinkRisk.BRAND_LOOKALIKE in risks("https://bank-melli.com"))
        assertTrue(LinkRisk.BRAND_LOOKALIKE in risks("https://saman24.com"))
    }

    @Test
    fun findsRiskyLinksInsideMessageText() {
        val findings = LinkSafety.assess(
            "حساب شما مسدود شد. برای رفع مسدودی: https://bit.ly/3abcDe، سپس کد را وارد کنید"
        )
        assertEquals(1, findings.size)
        assertEquals("bit.ly", findings.first().host)
    }

    @Test
    fun hostIgnoresSchemePortAndPath() {
        assertEquals("example.ir", LinkSafety.hostOf("HTTPS://Example.ir:8443/a/b?c=d"))
    }
}
