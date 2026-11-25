package org.fossify.messages.classifier

enum class TransactionDirection { CREDIT, DEBIT }

enum class MoneyUnit { RIAL, TOMAN }

/** What a bank SMS says. [amount] and [balance] are in [unit], exactly as the bank wrote them. */
data class Transaction(
    val direction: TransactionDirection,
    val amount: Long,
    val balance: Long?,
    val unit: MoneyUnit,
    val card: String?,
)

/**
 * Reads deposits and withdrawals out of bank SMS text. It returns null unless the direction and the amount are
 * both certain and the text also names an account, card or balance, so an ordinary message such as "I deposited
 * 500,000 toman for you" is never turned into a bank card.
 */
object TransactionParser {
    private const val PREFIX_WINDOW = 30
    private const val SUFFIX_WINDOW = 30
    private const val GROUP_SEPARATOR_ARABIC = '٬'
    private const val TOMAN_TO_RIAL = 10L
    private const val GROUP_SIGN = 1
    private const val GROUP_NUMBER = 2
    private const val GROUP_UNIT = 3

    private val MONEY = Regex("([+-]?)(\\d{1,3}(?:,\\d{3})+|\\d+)\\s*(ریال|تومان|rial|irr|toman)?")
    private val CARD_AFTER_STARS = Regex("\\*{2,}[-\\s]?(\\d{3,4})(?!\\d)")
    private val CARD_BEFORE_STARS = Regex("(?<!\\d)(\\d{4})\\s*\\*{2,}")

    private val BALANCE_WORDS = listOf("مانده", "موجودی", "balance")
    private val FEE_WORDS = listOf("کارمزد")
    private val CREDIT_WORDS = listOf("واریز", "بستانکار", "deposit", "credit")
    private val DEBIT_WORDS = listOf("برداشت", "بدهکار", "خرید", "پرداخت", "withdraw", "debit", "کسر")
    private val ACCOUNT_WORDS = listOf("حساب", "کارت")

    private enum class Role { BALANCE, FEE, OTHER }

    private data class Candidate(
        val value: Long,
        val sign: String,
        val unit: MoneyUnit?,
        val grouped: Boolean,
        val role: Role,
        val direction: TransactionDirection?,
    )

    fun parse(body: String): Transaction? {
        val text = TextNormalizer.normalize(body).replace(GROUP_SEPARATOR_ARABIC, ',')
        val candidates = candidatesOf(text)
        val amount = candidates.firstOrNull { it.role == Role.OTHER && it.direction != null } ?: return null
        val balance = candidates.firstOrNull { it.role == Role.BALANCE }
        val card = cardOf(text)
        val namesAccount = ACCOUNT_WORDS.any { text.contains(it) }
        if (balance == null && card == null && !namesAccount) return null

        val unit = amount.unit ?: candidates.firstNotNullOfOrNull { it.unit } ?: MoneyUnit.RIAL
        return Transaction(
            direction = amount.direction ?: return null,
            amount = amount.value,
            balance = balance?.value,
            unit = unit,
            card = card,
        )
    }

    private fun candidatesOf(text: String): List<Candidate> {
        val matches = MONEY.findAll(text).filter { isMoney(it) }.toList()
        var previousEnd = 0
        return matches.mapIndexedNotNull { index, match ->
            val nextStart = matches.getOrNull(index + 1)?.range?.first ?: text.length
            val prefix = text.substring(previousEnd, match.range.first).takeLast(PREFIX_WINDOW)
            val suffix = text.substring(match.range.last + 1, nextStart).take(SUFFIX_WINDOW)
            previousEnd = match.range.last + 1

            val number = match.groupValues[GROUP_NUMBER]
            val value = number.replace(",", "").toLongOrNull() ?: return@mapIndexedNotNull null
            val sign = match.groupValues[GROUP_SIGN]
            Candidate(
                value = value,
                sign = sign,
                unit = unitOf(match.groupValues[GROUP_UNIT]),
                grouped = number.contains(','),
                role = roleOf(prefix),
                direction = directionIn(prefix) ?: directionIn(suffix) ?: directionOfSign(sign),
            )
        }
    }

    /** A bare number is a date, a phone or a card; only grouped numbers and numbers with a unit are money. */
    private fun isMoney(match: MatchResult) =
        match.groupValues[GROUP_UNIT].isNotEmpty() || match.groupValues[GROUP_NUMBER].contains(',')

    private fun unitOf(word: String) = when (word) {
        "ریال", "rial", "irr" -> MoneyUnit.RIAL
        "تومان", "toman" -> MoneyUnit.TOMAN
        else -> null
    }

    private fun roleOf(prefix: String) = when {
        BALANCE_WORDS.any { prefix.contains(it) } -> Role.BALANCE
        FEE_WORDS.any { prefix.contains(it) } -> Role.FEE
        else -> Role.OTHER
    }

    private fun directionIn(window: String): TransactionDirection? {
        val credit = CREDIT_WORDS.maxOf { window.lastIndexOf(it) }
        val debit = DEBIT_WORDS.maxOf { window.lastIndexOf(it) }
        return when {
            credit < 0 && debit < 0 -> null
            credit > debit -> TransactionDirection.CREDIT
            else -> TransactionDirection.DEBIT
        }
    }

    private fun directionOfSign(sign: String) = when (sign) {
        "+" -> TransactionDirection.CREDIT
        "-" -> TransactionDirection.DEBIT
        else -> null
    }

    private fun cardOf(text: String): String? {
        return CARD_AFTER_STARS.find(text)?.groupValues?.get(1) ?: CARD_BEFORE_STARS.find(text)?.groupValues?.get(1)
    }

    /** Converts [amount] to rial, for comparisons across messages written in different units. */
    fun toRial(amount: Long, unit: MoneyUnit) = if (unit == MoneyUnit.TOMAN) amount * TOMAN_TO_RIAL else amount
}
