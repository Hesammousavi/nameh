package org.fossify.messages.helpers

import android.content.Context
import org.fossify.messages.classifier.FreshOtp
import org.fossify.messages.classifier.OtpCandidate
import org.fossify.messages.classifier.SenderShape
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.classifier.SmsClassifier
import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.classifier.TabsState
import org.fossify.messages.classifier.isMember
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.conversationsDB
import org.fossify.messages.extensions.messagesDB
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
        val advertisers = AdvertiserSenders.knownKeys(context)
        return conversations.map { conversation ->
            conversation.copy().also {
                it.category = categoryOf(
                    conversation,
                    config.getSenderOverride(conversation.phoneNumber),
                    AdvertiserSenders.isKnown(advertisers, conversation.phoneNumber)
                )
            }
        }
    }

    fun categoryOf(conversation: Conversation, override: SmsCategory?, knownAdvertiser: Boolean = false): SmsCategory {
        if (conversation.isGroupConversation) return SmsCategory.PERSONAL
        return SmsClassifier.classify(
            address = conversation.phoneNumber,
            body = conversation.snippet,
            isKnownContact = isKnownContact(conversation),
            senderOverride = override,
            knownAdvertiser = knownAdvertiser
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

    /**
     * Unread received messages per category (personal, services, promotions), the one source for both the tab
     * counts and the icon badge so the two can never disagree. A conversation counts as unread when the
     * conversation row says so; its message count comes from the messages table, and is at least 1.
     * Reads the database, so call it off the main thread.
     */
    fun unreadMessagesByCategory(context: Context): Map<SmsCategory, Int> {
        val unreadConversations = context.conversationsDB.getNonArchived().filter { !it.read }
        val unreadByThread = context.messagesDB.getUnreadCountsByThread().associate { it.threadId to it.unread }
        return categorize(context, unreadConversations)
            .groupBy { if (it.category == SmsCategory.UNKNOWN) SmsCategory.PERSONAL else it.category }
            .mapValues { (_, conversations) -> conversations.sumOf { maxOf(unreadByThread[it.threadId] ?: 0, 1) } }
    }

    /**
     * Unread received messages per tab id, from the same source as the icon badge. Personal, Services and
     * Promotions count their category, All counts everything and a tab the user made counts its own conversations.
     * Reads the database, so call it off the main thread.
     */
    fun unreadMessagesByTab(context: Context, state: TabsState): Map<String, Int> {
        val hidePromoInAll = context.config.hidePromoInAll
        val unreadConversations = context.conversationsDB.getNonArchived().filter { !it.read }
        val unreadByThread = context.messagesDB.getUnreadCountsByThread().associate { it.threadId to it.unread }
        val categorized = categorize(context, unreadConversations)
        fun total(list: List<Conversation>) = list.sumOf { maxOf(unreadByThread[it.threadId] ?: 0, 1) }
        return state.tabs.associate { tab ->
            tab.id to when {
                tab.id == TabsModel.ALL -> total(withoutPromo(categorized, hidePromoInAll))
                TabsModel.isBuiltin(tab.id) -> total(categorized.filter { TabsModel.tabFor(it.category) == tab.id })
                else -> total(categorized.filter { state.isMember(tab.id, it.threadId) })
            }
        }
    }

    /**
     * The one number the All tab and the icon badge both show: unread messages from [perCategory], without the
     * promotions when [hidePromo] keeps them out of All.
     */
    fun allTabTotal(perCategory: Map<SmsCategory, Int>, hidePromo: Boolean): Int {
        return perCategory.filterKeys { !(hidePromo && it == SmsCategory.PROMO) }.values.sum()
    }

    /** The list the All tab shows: everything, or everything but promotions when [hide] is on. */
    fun withoutPromo(categorized: List<Conversation>, hide: Boolean): List<Conversation> {
        return if (hide) categorized.filter { it.category != SmsCategory.PROMO } else categorized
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
