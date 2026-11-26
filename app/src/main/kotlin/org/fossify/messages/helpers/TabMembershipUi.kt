package org.fossify.messages.helpers

import android.util.TypedValue
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.toast
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.classifier.TabsEdit
import org.fossify.messages.classifier.customTabs
import org.fossify.messages.extensions.config
import org.fossify.messages.models.Conversation

/** Putting conversations into the tabs the user made, and taking them out again. */
class TabMembershipUi(
    private val activity: SimpleActivity,
    private val menu: TabMenu,
    private val onChanged: () -> Unit,
) {
    /** Asks which tab to put [conversations] in (or to make a new one) and does it. */
    fun chooseTab(conversations: List<Conversation>) {
        val custom = TabsStore.get(activity.config).customTabs()
        val names = custom.map { it.title.orEmpty() } + activity.getString(R.string.tab_new_option)
        var dialog: AlertDialog? = null
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        names.forEachIndexed { index, name ->
            list.addView(row(name) {
                dialog?.dismiss()
                if (index < custom.size) {
                    addTo(custom[index].id, conversations)
                } else {
                    menu.askNewTab { id -> addTo(id, conversations) }
                }
            })
        }
        activity.getAlertDialogBuilder()
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply { activity.setupDialogStuff(list, this, R.string.add_to_tab) { dialog = it } }
    }

    private fun row(text: String, onClick: () -> Unit) = TextView(activity).apply {
        val pad = (ROW_PADDING_DP * resources.displayMetrics.density).toInt()
        layoutParams = LinearLayout.LayoutParams(MATCH, ViewGroup.LayoutParams.WRAP_CONTENT)
        setPadding(pad, pad, pad, pad)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, ROW_TEXT_SP)
        setTextColor(activity.getProperTextColor())
        this.text = text
        val ripple = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        setBackgroundResource(ripple.resourceId)
        setOnClickListener { onClick() }
    }

    private fun addTo(id: String, conversations: List<Conversation>) {
        TabsStore.update(activity.config) { TabsEdit.addMembers(it, id, conversations.map { c -> c.threadId }) }
        activity.toast(R.string.tab_added_conversations)
        onChanged()
    }

    fun removeFrom(id: String, conversations: List<Conversation>) {
        TabsStore.update(activity.config) { TabsEdit.removeMembers(it, id, conversations.map { c -> c.threadId }) }
        onChanged()
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val ROW_PADDING_DP = 16
        const val ROW_TEXT_SP = 17f
    }
}
