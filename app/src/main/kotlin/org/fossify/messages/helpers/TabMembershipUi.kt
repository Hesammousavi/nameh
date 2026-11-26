package org.fossify.messages.helpers

import android.util.TypedValue
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.toast
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.classifier.TabsEdit
import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.extensions.config
import org.fossify.messages.models.Conversation

/**
 * Moving conversations between tabs. The tabs the user made hold the conversations they were given; Personal,
 * Services and Promotions hold what the sender is sorted into, so moving a conversation there changes that sender's
 * category (the same choice as "this is / is not a promotion", with an undo).
 */
class TabMembershipUi(
    private val activity: SimpleActivity,
    private val menu: TabMenu,
    private val onChanged: () -> Unit,
) {
    private class Choice(val label: String, @DrawableRes val icon: Int, val id: String?)

    /** Asks which tab to put [conversations] in (or to make a new one) and does it. */
    fun chooseTab(conversations: List<Conversation>) {
        val choices = TabsStore.get(activity.config).tabs
            .filter { it.id != TabsModel.ALL }
            .map { Choice(TabTitles.of(activity, it), iconOf(it.id), it.id) } +
            Choice(activity.getString(R.string.tab_new_option), org.fossify.commons.R.drawable.ic_plus_vector, null)
        var dialog: AlertDialog? = null
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        choices.forEach { choice ->
            list.addView(row(choice) {
                dialog?.dismiss()
                if (choice.id == null) {
                    menu.askNewTab { id -> addTo(id, conversations) }
                } else {
                    addTo(choice.id, conversations)
                }
            })
        }
        activity.getAlertDialogBuilder()
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply { activity.setupDialogStuff(list, this, R.string.add_to_tab) { dialog = it } }
    }

    @DrawableRes
    private fun iconOf(id: String): Int = when (id) {
        TabsModel.PERSONAL -> R.drawable.ic_nameh_person
        TabsModel.SERVICE -> R.drawable.ic_nameh_bell
        TabsModel.PROMO -> R.drawable.ic_nameh_tag
        else -> R.drawable.ic_nameh_folder
    }

    private fun row(choice: Choice, onClick: () -> Unit) = TextView(activity).apply {
        val pad = (ROW_PADDING_DP * resources.displayMetrics.density).toInt()
        layoutParams = LinearLayout.LayoutParams(MATCH, ViewGroup.LayoutParams.WRAP_CONTENT)
        setPadding(pad, pad, pad, pad)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, ROW_TEXT_SP)
        val icon = ContextCompat.getDrawable(activity, choice.icon)
        MenuRows.bind(this, choice.label, icon, activity.getProperTextColor())
        val ripple = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        setBackgroundResource(ripple.resourceId)
        setOnClickListener { onClick() }
    }

    private fun addTo(id: String, conversations: List<Conversation>) {
        val category = TabsModel.categoryOf(id)
        if (category != null) {
            moveToCategory(category, conversations)
            return
        }
        TabsStore.update(activity.config) { TabsEdit.addMembers(it, id, conversations.map { c -> c.threadId }) }
        activity.toast(R.string.tab_added_conversations)
        onChanged()
    }

    /** Group conversations always stay in Personal, so only one-to-one conversations can be moved. */
    private fun moveToCategory(category: SmsCategory, conversations: List<Conversation>) {
        val movable = conversations.filter { !it.isGroupConversation }
        if (movable.isEmpty()) {
            activity.toast(R.string.tab_groups_stay_personal)
            return
        }
        val previous = movable.associate { it.phoneNumber to activity.config.getSenderOverride(it.phoneNumber) }
        movable.forEach { activity.config.setSenderOverride(it.phoneNumber, category) }
        refreshConversations()
        SenderRulesUi.offerUndo(activity, category, previous)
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
