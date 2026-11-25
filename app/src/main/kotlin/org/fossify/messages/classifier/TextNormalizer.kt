package org.fossify.messages.classifier

/**
 * Makes Persian SMS text comparable: Persian/Arabic digits become ASCII, Arabic letter variants become
 * their Persian forms, invisible joiners and diacritics are dropped and whitespace is collapsed.
 */
object TextNormalizer {
    private val PERSIAN_DIGITS = '۰'..'۹'
    private val ARABIC_DIGITS = '٠'..'٩'
    private const val ARABIC_YEH = 'ي'
    private const val PERSIAN_YEH = 'ی'
    private const val ARABIC_KAF = 'ك'
    private const val PERSIAN_KAF = 'ک'
    private const val ARABIC_ALEF_MAKSURA = 'ى'
    private const val ALEF = 'ا'
    private const val ALEF_HAMZA_ABOVE = 'أ'
    private const val ALEF_HAMZA_BELOW = 'إ'
    private const val ZWNJ = '‌'
    private const val ZWJ = '‍'
    private const val TATWEEL = 'ـ'
    private val DIACRITICS = 'ً'..'ٟ'
    private val WHITESPACE = Regex("\\s+")

    fun normalize(input: String): String {
        val out = StringBuilder(input.length)
        for (c in input) {
            when {
                c in PERSIAN_DIGITS -> out.append('0' + (c - PERSIAN_DIGITS.first))
                c in ARABIC_DIGITS -> out.append('0' + (c - ARABIC_DIGITS.first))
                c == ARABIC_YEH || c == ARABIC_ALEF_MAKSURA -> out.append(PERSIAN_YEH)
                c == ARABIC_KAF -> out.append(PERSIAN_KAF)
                c == ALEF_HAMZA_ABOVE || c == ALEF_HAMZA_BELOW -> out.append(ALEF)
                c == ZWNJ -> out.append(' ')
                c == ZWJ || c == TATWEEL || c in DIACRITICS -> Unit
                else -> out.append(c.lowercaseChar())
            }
        }
        return WHITESPACE.replace(out, " ").trim()
    }
}
