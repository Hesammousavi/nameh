package org.fossify.messages.classifier

import org.fossify.messages.classifier.ClassifierRules as Rules

/**
 * How promotional a normalized text looks, and why.
 *
 * @param strongHits marketing words (and heavy emoji use) found; weak words never count here
 */
data class PromoScore(
    val score: Int,
    val strongHits: Int,
    val reasons: List<String>,
    val weakHits: Int = 0,
    val hasLink: Boolean = false,
) {
    /** Two strong hits, or one strong hit with enough supporting signals. */
    val isPromotion: Boolean
        get() = strongHits >= Rules.STRONG_HITS_ALONE || (strongHits >= 1 && score >= Rules.PROMO_THRESHOLD)

    /**
     * No strong marketing word, but still advertising: the sender has sent opt-out lines before, or an automated
     * sender packs a link and several weak words into one message.
     */
    fun looksLikeAdvertising(address: String, knownAdvertiser: Boolean): Boolean {
        if (knownAdvertiser) return true
        return !SenderShape.isMobileNumber(address) && hasLink && weakHits >= Rules.WEAK_ONLY_HITS
    }
}

/** Adds up the marketing signals of [ClassifierRules] for one message. */
object PromoScorer {
    private const val ASCII_LIMIT = 128

    /** A bill or due date with no marketing word in it, even when it arrives through an advertising line. */
    fun isBillNotice(text: String, promo: PromoScore) =
        promo.strongHits == 0 && Rules.SERVICE_NOTICE_WORDS.any { text.contains(it) }

    fun score(text: String): PromoScore {
        var score = 0
        var strongHits = 0
        val reasons = ArrayList<String>()

        val marketing = Rules.MARKETING_WORDS.distinct().filter { containsWord(text, it) }
        score += marketing.size * Rules.MARKETING_WEIGHT
        strongHits += marketing.size
        reasons += marketing.map { "word:$it" }

        val weakHits = Rules.WEAK_WORDS.count { containsWholeWord(text, it) }
        score += weakHits.coerceAtMost(Rules.WEAK_CAP)

        val hasLink = Rules.LINK.containsMatchIn(text)
        if (hasLink) {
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
        return PromoScore(score, strongHits, reasons, weakHits, hasLink)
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
