package org.fossify.messages.helpers

import android.app.Activity
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.extensions.config
import org.fossify.messages.models.Conversation

/**
 * What a tab shows: newest first with pinned conversations on top, and, when the user tapped the open tab, only the
 * unread conversations (see Config.unreadOnlyTabs).
 */
object TabSortFilter {

    fun apply(activity: Activity, category: SmsCategory?, conversations: List<Conversation>): ArrayList<Conversation> {
        val config = activity.config
        val key = (category ?: SmsCategory.UNKNOWN).id.toString()
        val shown = if (key in config.unreadOnlyTabs) conversations.filter { !it.read } else conversations
        val pinned = config.pinnedConversations
        val pinnedFirst = compareByDescending<Conversation> { pinned.contains(it.threadId.toString()) }
        return ArrayList(shown.sortedWith(pinnedFirst.thenByDescending { it.date }))
    }
}
