package org.fossify.messages.classifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionParserTest {

    private fun parsed(body: String) = TransactionParser.parse(body) ?: error("not parsed: $body")

    @Test
    fun withdrawalWithBalance() {
        val t = parsed("بانک نمونه: برداشت 1,250,000 ریال از حساب شما. مانده 8,430,000 ریال")
        assertEquals(TransactionDirection.DEBIT, t.direction)
        assertEquals(1_250_000L, t.amount)
        assertEquals(8_430_000L, t.balance)
        assertEquals(MoneyUnit.RIAL, t.unit)
    }

    @Test
    fun depositWithPersianDigitsAndSeparator() {
        val t = parsed("واریز ۲٬۵۰۰٬۰۰۰ ریال به حساب شما\nموجودی: ۱۰٬۰۰۰٬۰۰۰ ریال")
        assertEquals(TransactionDirection.CREDIT, t.direction)
        assertEquals(2_500_000L, t.amount)
        assertEquals(10_000_000L, t.balance)
    }

    @Test
    fun directionAfterAmountAndCardDigits() {
        val t = parsed("مبلغ 500,000 ریال از کارت ****1234 برداشت شد")
        assertEquals(TransactionDirection.DEBIT, t.direction)
        assertEquals(500_000L, t.amount)
        assertEquals("1234", t.card)
        assertNull(t.balance)
    }

    @Test
    fun cardDigitsBeforeStars() {
        assertEquals("6037", parsed("خرید 90,000 تومان 6037** مانده 1,000,000").card)
    }

    @Test
    fun tomanIsKeptAndConvertible() {
        val t = parsed("خرید 90,000 تومان از کارت **5555")
        assertEquals(MoneyUnit.TOMAN, t.unit)
        assertEquals(900_000L, TransactionParser.toRial(t.amount, t.unit))
    }

    @Test
    fun signedAmountsNeedNoWord() {
        val t = parsed("+3,000,000 مانده: 4,000,000 حساب 123")
        assertEquals(TransactionDirection.CREDIT, t.direction)
        assertEquals(3_000_000L, t.amount)
    }

    @Test
    fun feeIsNotTheAmount() {
        val t = parsed("کارمزد 3,500 ریال. برداشت 200,000 ریال از حساب. مانده 1,000,000")
        assertEquals(200_000L, t.amount)
    }

    @Test
    fun personalMessageIsNotACard() {
        assertNull(TransactionParser.parse("واریز کردم 500,000 تومان برات"))
    }

    @Test
    fun ambiguousOrMissingPartsGiveNothing() {
        assertNull(TransactionParser.parse("مانده حساب شما 5,000,000 ریال است"))
        assertNull(TransactionParser.parse("کد تایید شما 48213 است"))
        assertNull(TransactionParser.parse("جلسه فردا ساعت 10 است"))
    }
}
