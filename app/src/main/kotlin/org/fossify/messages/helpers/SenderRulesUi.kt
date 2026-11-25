package org.fossify.messages.helpers

import android.app.Activity
import androidx.appcompat.app.AlertDialog
import com.google.android.material.snackbar.Snackbar
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.R
import org.fossify.messages.classifier.SmsCategory
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.conversationsDB

/** The two ways to take back a "this sender is / is not a promotion" choice. */
object SenderRulesUi {

    /** Offers to undo a choice just made. [previous] is what each address had before (null = no override). */
    fun offerUndo(activity: Activity, category: SmsCategory, previous: Map<String, SmsCategory?>) {
        val root = activity.findViewById<android.view.View>(android.R.id.content) ?: return
        val message = activity.getString(R.string.sender_moved_to, categoryName(activity, category))
        Snackbar.make(root, message, Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) {
                activity.config.restoreSenderOverrides(previous)
                refreshConversations()
            }
            .show()
    }

    /** Lists every choice the user made and lets them remove some. */
    fun showChoices(activity: Activity) {
        ensureBackgroundThread {
            val titles = activity.conversationsDB.getAllConversations()
                .filter { !it.isGroupConversation }
                .associate { senderKey(it.phoneNumber) to it.title }
            val choices = activity.config.senderOverrideList().map { (key, category) ->
                val name = titles[key] ?: SenderDirectory.nameFor(key) ?: key
                Choice(key, "$name - ${categoryName(activity, category)}")
            }
            activity.runOnUiThread { showDialog(activity, choices) }
        }
    }

    private data class Choice(val key: String, val label: String)

    private fun showDialog(activity: Activity, choices: List<Choice>) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (choices.isEmpty()) {
            activity.toast(R.string.sender_choices_empty)
            return
        }
        val checked = BooleanArray(choices.size)
        AlertDialog.Builder(activity)
            .setTitle(R.string.sender_choices)
            .setMultiChoiceItems(choices.map { it.label }.toTypedArray(), checked) { _, index, isChecked ->
                checked[index] = isChecked
            }
            .setPositiveButton(R.string.sender_choices_remove) { _, _ ->
                choices.filterIndexed { index, _ -> checked[index] }
                    .forEach { activity.config.removeSenderOverrideKey(it.key) }
                refreshConversations()
            }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .show()
    }

    private fun categoryName(activity: Activity, category: SmsCategory) = activity.getString(
        when (category) {
            SmsCategory.PROMO -> R.string.tab_promotions
            SmsCategory.SERVICE -> R.string.tab_service
            else -> R.string.tab_personal
        }
    )
}
