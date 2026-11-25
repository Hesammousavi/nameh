package org.fossify.messages.classifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FreshOtpTest {
    private val now = 1_800_000_000_000L
    private val nowSeconds = (now / 1000).toInt()

    private fun candidate(
        threadId: Long,
        snippet: String,
        ageSeconds: Int = 30,
        read: Boolean = false,
        override: SmsCategory? = null,
    ) = OtpCandidate(
        threadId = threadId,
        title = "Sender$threadId",
        address = "3000$threadId",
        snippet = snippet,
        dateSeconds = nowSeconds - ageSeconds,
        read = read,
        isKnownContact = false,
        senderOverride = override,
    )

    @Test
    fun picksTheNewestUnreadFreshCode() {
        val otp = FreshOtp.pick(
            listOf(
                candidate(1, "کد تایید: 111111", ageSeconds = 200),
                candidate(2, "کد ورود شما: ۲۲۲۲۲۲", ageSeconds = 20),
            ),
            now
        )
        assertEquals(2L, otp?.threadId)
        assertEquals("222222", otp?.code)
    }

    @Test
    fun ignoresReadStaleAndNonCodeMessages() {
        val candidates = listOf(
            candidate(1, "کد تایید: 111111", read = true),
            candidate(2, "کد تایید: 222222", ageSeconds = 11 * 60),
            candidate(3, "تخفیف ویژه برای شما. لغو 11"),
            candidate(4, "سلام، فردا جلسه داریم؟"),
        )
        assertNull(FreshOtp.pick(candidates, now))
    }

    @Test
    fun aUserOverrideThatSaysPromotionHidesTheBanner() {
        val otp = FreshOtp.pick(listOf(candidate(1, "کد تایید: 111111", override = SmsCategory.PROMO)), now)
        assertNull(otp)
    }

    @Test
    fun keyChangesWithEachNewCodeFromTheSameSender() {
        val first = FreshOtp(7, "Bank", "111111", 100)
        val second = FreshOtp(7, "Bank", "222222", 160)
        assertNotEquals(first.key, second.key)
    }
}
