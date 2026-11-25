package org.fossify.messages.classifier

/** Category of an SMS conversation as shown in the tabs. [id] is persisted in settings, do not renumber. */
enum class SmsCategory(val id: Int) {
    UNKNOWN(0),
    PERSONAL(1),
    SERVICE(2),
    PROMO(3);

    companion object {
        fun fromId(id: Int): SmsCategory = entries.firstOrNull { it.id == id } ?: UNKNOWN
    }
}

enum class SmsSubtype { NONE, OTP, TRANSACTION }

/**
 * Outcome of [SmsClassifier.classify].
 *
 * @param score promotion score that led to the decision, kept for debugging and tests
 * @param reasons short machine-readable tags explaining the decision, for example `opt_out`
 */
data class ClassificationResult(
    val category: SmsCategory,
    val subtype: SmsSubtype = SmsSubtype.NONE,
    val score: Int = 0,
    val reasons: List<String> = emptyList(),
)
