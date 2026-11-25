package org.fossify.messages.classifier

/** The few facts about a conversation that are needed to decide whether it holds a fresh one-time code. */
data class OtpCandidate(
    val threadId: Long,
    val title: String,
    val address: String,
    val snippet: String,
    val dateSeconds: Int,
    val read: Boolean,
    val isKnownContact: Boolean,
    val senderOverride: SmsCategory?,
)

/** An unread one-time code that arrived recently enough to still be useful. */
data class FreshOtp(val threadId: Long, val title: String, val code: String, val dateSeconds: Int) {
    /** Identifies this exact code, so dismissing it does not hide the next one from the same sender. */
    val key: String get() = "$threadId:$dateSeconds"

    companion object {
        /** Codes usually expire within minutes; ten is generous and keeps stale codes off the screen. */
        const val FRESH_WINDOW_MS = 10 * 60 * 1000L
        private const val MS_PER_SECOND = 1000L

        /** The newest unread, still-fresh one-time code among [candidates], or null. */
        fun pick(candidates: List<OtpCandidate>, nowMs: Long, windowMs: Long = FRESH_WINDOW_MS): FreshOtp? {
            return candidates
                .filter { !it.read && nowMs - it.dateSeconds * MS_PER_SECOND in 0..windowMs }
                .sortedByDescending { it.dateSeconds }
                .firstNotNullOfOrNull { candidate ->
                    val result = SmsClassifier.classify(
                        candidate.address, candidate.snippet, candidate.isKnownContact, candidate.senderOverride
                    )
                    val isOtp = result.subtype == SmsSubtype.OTP
                    val code = if (isOtp) SmsClassifier.extractOtp(candidate.snippet) else null
                    code?.let { FreshOtp(candidate.threadId, candidate.title, it, candidate.dateSeconds) }
                }
        }
    }
}
