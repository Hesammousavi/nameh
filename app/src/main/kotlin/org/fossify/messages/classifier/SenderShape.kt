package org.fossify.messages.classifier

/** What the sender address itself tells us: an Iranian mobile number, an automated sender, or a foreign number. */
object SenderShape {
    private val IRAN_MOBILE = Regex("^9\\d{9}$")

    fun isMobileNumber(address: String): Boolean {
        val digits = address.filter { it.isDigit() }
        val national = when {
            digits.startsWith("0098") -> digits.removePrefix("0098")
            digits.startsWith("98") -> digits.removePrefix("98")
            digits.startsWith("0") -> digits.removePrefix("0")
            else -> digits
        }
        return IRAN_MOBILE.matches(national)
    }

    /**
     * Category for a sender when the text gave no signal. Mobile numbers are people. Anything else is an automated
     * sender (short code, service line such as 1000xxxxxx, or an alphanumeric id), except numbers in international
     * format from another country, which are treated as people.
     */
    fun defaultCategory(address: String): SmsCategory {
        if (isMobileNumber(address)) return SmsCategory.PERSONAL
        val trimmed = address.trim()
        val hasLetters = trimmed.any { it.isLetter() }
        val isForeignNumber = (trimmed.startsWith("+") && !trimmed.startsWith("+98")) ||
            (trimmed.startsWith("00") && !trimmed.startsWith("0098"))
        return if (!hasLetters && isForeignNumber) SmsCategory.PERSONAL else SmsCategory.SERVICE
    }
}
