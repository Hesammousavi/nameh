package org.fossify.messages.helpers

import org.fossify.messages.classifier.SmsCategory

private const val KEY_SEPARATOR = '|'
private const val MIN_NUMBER_DIGITS = 7
private const val NUMBER_KEY_DIGITS = 10

/** The category the user chose for this sender ("is a promotion" / "is not"), or null if they never chose. */
fun Config.getSenderOverride(address: String): SmsCategory? {
    val key = senderKey(address)
    val entry = senderOverrideEntries.firstOrNull { it.substringBeforeLast(KEY_SEPARATOR) == key } ?: return null
    return SmsCategory.fromId(entry.substringAfterLast(KEY_SEPARATOR).toIntOrNull() ?: 0)
        .takeIf { it != SmsCategory.UNKNOWN }
}

/** Remembers [category] for this sender, or forgets the override when it is null. */
fun Config.setSenderOverride(address: String, category: SmsCategory?) {
    val key = senderKey(address)
    val kept = senderOverrideEntries.filterNot { it.substringBeforeLast(KEY_SEPARATOR) == key }.toSet()
    senderOverrideEntries = if (category == null) kept else kept + "$key$KEY_SEPARATOR${category.id}"
}

/** Every override the user made, as (sender key, category). The key is the one [senderKey] gives. */
fun Config.senderOverrideList(): List<Pair<String, SmsCategory>> {
    return senderOverrideEntries.mapNotNull { entry ->
        val category = SmsCategory.fromId(entry.substringAfterLast(KEY_SEPARATOR).toIntOrNull() ?: 0)
        if (category == SmsCategory.UNKNOWN) null else entry.substringBeforeLast(KEY_SEPARATOR) to category
    }.sortedBy { it.first }
}

/** Forgets the override stored under [key] (a key from [senderOverrideList]). */
fun Config.removeSenderOverrideKey(key: String) {
    senderOverrideEntries = senderOverrideEntries.filterNot { it.substringBeforeLast(KEY_SEPARATOR) == key }.toSet()
}

/** Puts back what [previous] holds for each address: a category, or no override when null. */
fun Config.restoreSenderOverrides(previous: Map<String, SmsCategory?>) {
    previous.forEach { (address, category) -> setSenderOverride(address, category) }
}

/** Numbers are compared by their last 10 digits so +98 and 0 prefixes match; other ids by lowercase text. */
internal fun senderKey(address: String): String {
    val digits = address.filter { it.isDigit() }
    val isNumber = address.none { it.isLetter() } && digits.length >= MIN_NUMBER_DIGITS
    return if (isNumber) digits.takeLast(NUMBER_KEY_DIGITS) else address.lowercase()
}
