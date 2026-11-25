package org.fossify.messages.helpers

import android.content.Context
import org.fossify.messages.classifier.FreshOtp
import org.fossify.messages.classifier.OtpCandidate
import org.fossify.messages.classifier.SenderShape
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.classifier.SmsClassifier
import org.fossify.messages.extensions.config
import org.fossify.messages.models.Conversation

/** Applies [SmsClassifier] to conversations, honouring the user's per-sender overrides. */
object ConversationCategorizer {

    /**
     * Returns copies of [conversations] with [Conversation.category] set. Copies are returned so that the cached
     * objects used for change detection elsewhere stay untouched. When categories are switched off in settings
     * every conversation is returned as [SmsCategory.UNKNOWN].
     */
    fun categorize(context: Context, conversations: List<Conversation>): List<Conversation> {
        if (!context.config.categoriesEnabled) return conversations
        val config = context.config
        return conversations.map { conversation ->
            conversation.copy().also {
                it.category = categoryOf(conversation, config.getSenderOverride(conversation.phoneNumber))
            }
        }
    }

    fun categoryOf(conversation: Conversation, override: SmsCategory?): SmsCategory {
        if (conversation.isGroupConversation) return SmsCategory.PERSONAL
        return SmsClassifier.classify(
            address = conversation.phoneNumber,
            body = conversation.snippet,
            isKnownContact = isKnownContact(conversation),
            senderOverride = override
        ).category
    }

    /**
     * A conversation title differs from the number only when the sender is in contacts (or the user renamed it),
     * and then it contains letters. Automated senders such as "Snapp" have title == number.
     */
    fun isKnownContact(conversation: Conversation): Boolean {
        val title = conversation.title.trim()
        return title.isNotEmpty() && title != conversation.phoneNumber.trim() && title.any { it.isLetter() } &&
            !SenderDirectory.contains(conversation.phoneNumber)
    }

    /** The category a conversation falls back to when the user says "not a promotion". */
    fun nonPromoCategory(conversation: Conversation): SmsCategory {
        return if (SenderShape.isMobileNumber(conversation.phoneNumber)) SmsCategory.PERSONAL else SmsCategory.SERVICE
    }

    /** Unread conversations per category, used for the tab badges. */
    fun unreadCounts(categorized: List<Conversation>): Map<SmsCategory, Int> {
        return categorized.filter { !it.read }.groupingBy { it.category }.eachCount()
    }

    /** The conversations of one tab. [category] null (tabs switched off) means all of them. */
    fun inCategory(categorized: List<Conversation>, category: SmsCategory?): List<Conversation> {
        return when (category) {
            SmsCategory.PERSONAL ->
                categorized.filter { it.category == SmsCategory.PERSONAL || it.category == SmsCategory.UNKNOWN }

            SmsCategory.SERVICE, SmsCategory.PROMO -> categorized.filter { it.category == category }
            else -> categorized
        }
    }

    /** Unread conversations recent enough to hold a still-useful one-time code, as input for [FreshOtp]. */
    fun otpCandidates(context: Context, categorized: List<Conversation>, nowMs: Long): List<OtpCandidate> {
        val config = context.config
        return categorized
            .filter { !it.read && nowMs - it.date * MS_PER_SECOND <= FreshOtp.FRESH_WINDOW_MS }
            .map {
                OtpCandidate(
                    threadId = it.threadId,
                    title = it.title,
                    address = it.phoneNumber,
                    snippet = it.snippet,
                    dateSeconds = it.date,
                    read = it.read,
                    isKnownContact = isKnownContact(it),
                    senderOverride = config.getSenderOverride(it.phoneNumber)
                )
            }
    }

    private const val MS_PER_SECOND = 1000L
}
