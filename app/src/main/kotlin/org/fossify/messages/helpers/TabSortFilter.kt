package org.fossify.messages.helpers

import android.app.Activity
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.appcompat.app.AlertDialog
import org.fossify.messages.R
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.extensions.config
import org.fossify.messages.models.Conversation

/**
 * Sorting and filtering of the list, remembered per tab: the Promotions tab can show only unread messages from the
 * oldest, while Personal stays as it is. Pinned conversations always stay on top.
 */
object TabSortFilter {
    private const val PADDING_DP = 24
    private const val SPACING_DP = 8

    fun apply(activity: Activity, category: SmsCategory?, conversations: List<Conversation>): ArrayList<Conversation> {
        val config = activity.config
        val key = (category ?: SmsCategory.UNKNOWN).id.toString()
        val shown = if (key in config.unreadOnlyTabs) conversations.filter { !it.read } else conversations
        val pinned = config.pinnedConversations
        val byDate = if (key in config.oldestFirstTabs) {
            compareBy<Conversation> { it.date }
        } else {
            compareByDescending<Conversation> { it.date }
        }
        val pinnedFirst = compareByDescending<Conversation> { pinned.contains(it.threadId.toString()) }
        return ArrayList(shown.sortedWith(pinnedFirst.then(byDate)))
    }

    private fun Set<String>.with(key: String, on: Boolean) = if (on) this + key else this - key

    fun showDialog(activity: Activity, category: SmsCategory?, onChanged: () -> Unit) {
        val config = activity.config
        val key = (category ?: SmsCategory.UNKNOWN).id.toString()
        val density = activity.resources.displayMetrics.density
        val padding = (PADDING_DP * density).toInt()
        val spacing = (SPACING_DP * density).toInt()

        val newest = RadioButton(activity).apply { setText(R.string.sort_newest_first); id = R.id.sort_newest_first }
        val oldest = RadioButton(activity).apply { setText(R.string.sort_oldest_first); id = R.id.sort_oldest_first }
        val group = RadioGroup(activity).apply {
            addView(newest)
            addView(oldest)
            check(if (key in config.oldestFirstTabs) oldest.id else newest.id)
        }
        val unreadOnly = CheckBox(activity).apply {
            setText(R.string.filter_unread_only)
            isChecked = key in config.unreadOnlyTabs
            setPadding(0, spacing, 0, 0)
        }
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding / 2, padding, 0)
            addView(group, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(unreadOnly, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        AlertDialog.Builder(activity)
            .setTitle(R.string.sort_and_filter)
            .setView(content)
            .setPositiveButton(R.string.apply) { _, _ ->
                config.oldestFirstTabs = config.oldestFirstTabs.with(key, group.checkedRadioButtonId == oldest.id)
                config.unreadOnlyTabs = config.unreadOnlyTabs.with(key, unreadOnly.isChecked)
                onChanged()
            }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .show()
    }
}
