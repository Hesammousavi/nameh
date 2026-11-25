package org.fossify.messages.helpers

import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import org.fossify.messages.classifier.TextNormalizer
import org.fossify.messages.interfaces.ConversationsDao
import org.fossify.messages.interfaces.MessagesDao
import org.fossify.messages.models.Conversation
import org.fossify.messages.models.Message

/**
 * Search that treats Persian, Arabic and Latin digits, and the Arabic and Persian forms of ی/ک, as the same.
 * SQLite's LIKE cannot do that, so ids and text are matched here and only the hits are loaded in full.
 */
object SearchMatcher {
    private const val IDS_PER_QUERY = 500

    fun messages(dao: MessagesDao, query: String): List<Message> {
        val ids = dao.getIdsAndBodies().filter { TextNormalizer.foldedContains(it.body, query) }.map { it.id }
        return ids.chunked(IDS_PER_QUERY).flatMap { dao.getMessagesWithIds(it) }
    }

    fun conversations(dao: ConversationsDao, query: String): List<Conversation> {
        return dao.getAllConversations().filter { TextNormalizer.foldedContains(it.title, query) }
    }

    /** [text] with every match of [query] coloured and bold. */
    fun highlight(text: String, query: String, color: Int): CharSequence {
        val ranges = TextNormalizer.findRanges(text, query)
        if (ranges.isEmpty()) return text
        return SpannableString(text).apply {
            ranges.forEach {
                setSpan(ForegroundColorSpan(color), it.first, it.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(StyleSpan(Typeface.BOLD), it.first, it.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }
}
