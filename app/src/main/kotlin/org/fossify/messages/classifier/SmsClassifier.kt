package org.fossify.messages.classifier

import org.fossify.messages.classifier.ClassifierRules as Rules

/**
 * Decides whether an SMS is personal, a service message (one-time codes, banks, government) or a promotion.
 *
 * Wrongly filing a code or a bank message as a promotion is far worse than showing a promotion as important, so
 * the checks run in an order that protects the important kinds: override, contact, explicit one-time code,
 * opt-out phrase, loose code, transaction, promotion score, sender shape. Pure Kotlin with no Android types so it
 * is unit-testable.
 */
object SmsClassifier {
    private val DEBIT_OR_CREDIT = listOf("برداشت", "واریز", "کارمزد", "حواله")

    fun classify(
        address: String,
        body: String,
        isKnownContact: Boolean = false,
        senderOverride: SmsCategory? = null,
        knownAdvertiser: Boolean = false,
    ): ClassificationResult {
        val text = TextNormalizer.normalize(body)
        return decideBySender(senderOverride, isKnownContact)
            ?: decideByExplicitCode(text)
            ?: decideByOptOut(text)
            ?: decideByLooseCode(text)
            ?: decideByContent(address, text, knownAdvertiser)
    }

    /** The first plausible 4-8 digit code in a one-time-code message, or null. */
    fun extractOtp(body: String): String? {
        val text = TextNormalizer.normalize(body)
        if (!Rules.OTP_PHRASES.containsMatchIn(text) && !Rules.OTP_LOOSE.containsMatchIn(text)) return null
        return Rules.CODE.find(text)?.value
    }

    private fun decideBySender(senderOverride: SmsCategory?, isKnownContact: Boolean): ClassificationResult? {
        return when {
            senderOverride != null && senderOverride != SmsCategory.UNKNOWN ->
                ClassificationResult(senderOverride, reasons = listOf("override"))

            isKnownContact -> ClassificationResult(SmsCategory.PERSONAL, reasons = listOf("contact"))
            else -> null
        }
    }

    /**
     * Explicit one-time-code wording plus a code. This goes before the opt-out check because codes sent through
     * advertising lines sometimes carry a «لغو 11» footer, and filing a login code as a promotion is the worst error.
     */
    private fun decideByExplicitCode(text: String): ClassificationResult? {
        val isCode = Rules.OTP_PHRASES.containsMatchIn(text) && Rules.CODE.containsMatchIn(text)
        return if (isCode) otp() else null
    }

    private fun decideByOptOut(text: String): ClassificationResult? {
        if (Rules.OPT_OUT.none { it.containsMatchIn(text) }) return null
        val promo = PromoScorer.score(text)
        if (PromoScorer.isBillNotice(text, promo)) {
            return ClassificationResult(SmsCategory.SERVICE, score = promo.score, reasons = listOf("bill_notice"))
        }
        return ClassificationResult(
            SmsCategory.PROMO, score = Rules.OPT_OUT_WEIGHT, reasons = listOf("opt_out") + promo.reasons
        )
    }

    /** «کد: 123456» is only trusted when there was no opt-out line, since ads also say «با کد: 1234». */
    private fun decideByLooseCode(text: String): ClassificationResult? {
        return if (Rules.OTP_LOOSE.containsMatchIn(text)) otp(reason = "otp_loose") else null
    }

    private fun decideByContent(address: String, text: String, knownAdvertiser: Boolean): ClassificationResult {
        val promo = PromoScorer.score(text)
        val hasAmount = Rules.AMOUNT.containsMatchIn(text)
        val isDebitOrCredit = hasAmount && DEBIT_OR_CREDIT.any { text.contains(it) }
        val isTransaction = isDebitOrCredit || isOtherTransaction(text, hasAmount)
        val heavilyMarketed = promo.strongHits >= Rules.STRONG_HITS_ALONE

        return when {
            // A real debit/credit message wins over a stray marketing word, but not over a clear advertisement.
            isDebitOrCredit && !heavilyMarketed -> transaction(promo)
            promo.isPromotion ->
                ClassificationResult(SmsCategory.PROMO, score = promo.score, reasons = promo.reasons)

            isTransaction -> transaction(promo)
            !PromoScorer.isBillNotice(text, promo) && promo.looksLikeAdvertising(address, knownAdvertiser) ->
                ClassificationResult(
                    SmsCategory.PROMO, score = promo.score,
                    reasons = listOf(if (knownAdvertiser) "advertiser" else "weak_words") + promo.reasons
                )

            else -> ClassificationResult(
                SenderShape.defaultCategory(address), score = promo.score, reasons = listOf("sender") + promo.reasons
            )
        }
    }

    private fun isOtherTransaction(text: String, hasAmount: Boolean): Boolean {
        if (!hasAmount) return false
        val strong = Rules.STRONG_TRANSACTION_WORDS.any { text.contains(it) }
        // «خرید» and «پرداخت» also appear in ads, so they need an account or card token as well
        val weak = Rules.WEAK_TRANSACTION_WORDS.any { text.contains(it) } && Rules.ACCOUNT_TOKENS.containsMatchIn(text)
        return strong || weak
    }

    private fun otp(reason: String = "otp") =
        ClassificationResult(SmsCategory.SERVICE, SmsSubtype.OTP, reasons = listOf(reason))

    private fun transaction(promo: PromoScore) = ClassificationResult(
        SmsCategory.SERVICE, SmsSubtype.TRANSACTION, promo.score, listOf("transaction") + promo.reasons
    )
}
