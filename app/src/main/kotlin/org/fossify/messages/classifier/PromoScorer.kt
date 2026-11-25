package org.fossify.messages.classifier

import org.fossify.messages.classifier.ClassifierRules as Rules

/**
 * How promotional a normalized text looks, and why.
 *
 * @param strongHits marketing words (and heavy emoji use) found; weak words never count here
 */
data class PromoScore(val score: Int, val strongHits: Int, val reasons: List<String>) {
    /** Two strong hits, or one strong hit with enough supporting signals. */
    val isPromotion: Boolean
        get() = strongHits >= Rules.STRONG_HITS_ALONE || (strongHits >= 1 && score >= Rules.PROMO_THRESHOLD)
}

/** Adds up the marketing signals of [ClassifierRules] for one message. */
object PromoScorer {
    private const val ASCII_LIMIT = 128

    fun score(text: String): PromoScore {
        var score = 0
        var strongHits = 0
        val reasons = ArrayList<String>()

        val marketing = Rules.MARKETING_WORDS.distinct().filter { containsWord(text, it) }
        score += marketing.size * Rules.MARKETING_WEIGHT
        strongHits += marketing.size
        reasons += marketing.map { "word:$it" }

        score += Rules.WEAK_WORDS.count { containsWholeWord(text, it) }.coerceAtMost(Rules.WEAK_CAP)

        if (Rules.LINK.containsMatchIn(text)) {
            score += Rules.LINK_WEIGHT
            reasons += "link"
        }
        if (Rules.SHORT_LINK.containsMatchIn(text)) {
            score += Rules.SHORT_LINK_WEIGHT
            reasons += "short_link"
        }

        val emojis = Rules.EMOJI.findAll(text).count()
        when {
            emojis >= Rules.EMOJI_STRONG_COUNT -> {
                score += Rules.EMOJI_STRONG_WEIGHT
                strongHits += 1
                reasons += "emoji"
            }

            emojis > 0 -> {
                score += Rules.EMOJI_WEAK_WEIGHT
                reasons += "emoji"
            }
        }
        return PromoScore(score, strongHits, reasons)
    }

    /** ASCII words need word boundaries (so "off" does not match "office"); Persian words are substring matches. */
    private fun containsWord(text: String, word: String): Boolean {
        return if (word.all { it.code < ASCII_LIMIT }) {
            Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(text)
        } else {
            text.contains(word)
        }
    }

    /** Whole-word match for any script: the neighbours must not be letters or digits. */
    private fun containsWholeWord(text: String, word: String): Boolean {
        var from = 0
        while (true) {
            val i = text.indexOf(word, from)
            if (i < 0) return false
            if (isBoundary(text.getOrNull(i - 1)) && isBoundary(text.getOrNull(i + word.length))) return true
            from = i + 1
        }
    }

    private fun isBoundary(c: Char?) = c == null || !c.isLetterOrDigit()
}
