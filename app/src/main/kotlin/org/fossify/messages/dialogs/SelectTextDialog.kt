package org.fossify.messages.dialogs

import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.extensions.copyToClipboard
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.messages.R
import org.fossify.messages.databinding.DialogSelectTextBinding

/**
 * Shows one message as plain selectable text so just a part of it can be picked (long press a word, drag the
 * handles). "Copy" copies the picked part, or the whole message when nothing is picked.
 */
class SelectTextDialog(val activity: BaseSimpleActivity, val text: String) {
    init {
        val binding = DialogSelectTextBinding.inflate(activity.layoutInflater).apply {
            dialogSelectTextValue.text = text
        }

        activity.getAlertDialogBuilder()
            .setPositiveButton(R.string.copy_selection) { _, _ ->
                val view = binding.dialogSelectTextValue
                val start = minOf(view.selectionStart, view.selectionEnd)
                val end = maxOf(view.selectionStart, view.selectionEnd)
                val picked = if (start >= 0 && end > start) text.substring(start, end) else text
                activity.copyToClipboard(picked)
            }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(binding.root, this, titleId = R.string.select_text_hint)
            }
    }
}
