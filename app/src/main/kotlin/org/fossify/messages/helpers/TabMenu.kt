package org.fossify.messages.helpers

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListPopupWindow
import android.widget.TextView
import androidx.annotation.StringRes
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.showKeyboard
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.classifier.TabsEdit
import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.classifier.TabsState
import org.fossify.messages.classifier.find
import org.fossify.messages.databinding.DialogTabNameBinding
import org.fossify.messages.extensions.config

/** What the tab menu asks the main screen to do. */
class TabMenuActions(
    val onChanged: (selectedId: String?) -> Unit,
    val onToggleUnreadOnly: (String) -> Unit,
    val onMarkAllRead: (String) -> Unit,
)

/**
 * The menu behind a long press on a tab: move it, rename it, mute it, mark it read, show only unread, make it the tab
 * the app opens on, delete it (only tabs the user made), and add a new tab.
 */
class TabMenu(private val activity: SimpleActivity, private val actions: TabMenuActions) {

    private class Entry(val label: String, val run: () -> Unit)

    fun show(tabId: String, anchor: View) {
        val state = TabsStore.get(activity.config)
        val index = state.tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return
        val entries = buildList {
            addAll(moveEntries(state, tabId, index, anchor))
            add(Entry(string(R.string.tab_rename)) { askRename(tabId) })
            val muted = state.tabs[index].muted
            add(Entry(string(if (muted) R.string.tab_unmute else R.string.tab_mute)) {
                change(selected = null) { TabsEdit.toggleMute(it, tabId) }
            })
            add(Entry(string(R.string.tab_mark_all_read)) { actions.onMarkAllRead(tabId) })
            val unreadOnly = tabId in activity.config.unreadOnlyTabs
            add(
                Entry(string(if (unreadOnly) R.string.tab_show_all_messages else R.string.tab_show_unread)) {
                    actions.onToggleUnreadOnly(tabId)
                }
            )
            val isStart = state.startTabId == tabId
            add(Entry(string(if (isStart) R.string.tab_unpin_start else R.string.tab_pin_start)) {
                change(selected = null) { TabsEdit.toggleStart(it, tabId) }
            })
            if (!TabsModel.isBuiltin(tabId)) add(Entry(string(R.string.tab_delete)) { askDelete(tabId) })
            add(Entry(string(R.string.tab_add)) { askNewTab() })
        }
        popup(anchor, entries)
    }

    private fun moveEntries(state: TabsState, tabId: String, index: Int, anchor: View): List<Entry> {
        // "earlier" sits on the right of the screen in a right-to-left language
        val rtl = anchor.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val earlier = string(if (rtl) R.string.tab_move_right else R.string.tab_move_left)
        val later = string(if (rtl) R.string.tab_move_left else R.string.tab_move_right)
        return buildList {
            if (index > 0) add(Entry(earlier) { change(selected = tabId) { TabsEdit.move(it, tabId, -1) } })
            if (index < state.tabs.size - 1) {
                add(Entry(later) { change(selected = tabId) { TabsEdit.move(it, tabId, 1) } })
            }
        }
    }

    private fun change(selected: String?, edit: (TabsState) -> TabsState) {
        TabsStore.update(activity.config, edit)
        actions.onChanged(selected)
    }

    private fun askRename(tabId: String) {
        val current = TabsStore.get(activity.config).find(tabId)?.title.orEmpty()
        askName(R.string.tab_rename, current) { name ->
            change(selected = null) { TabsEdit.rename(it, tabId, name) }
        }
    }

    private fun askDelete(tabId: String) {
        val state = TabsStore.get(activity.config)
        val name = state.find(tabId)?.title ?: return
        ConfirmationDialog(activity, activity.getString(R.string.tab_delete_confirm, name)) {
            change(selected = TabsModel.PERSONAL) { TabsEdit.delete(it, tabId) }
        }
    }

    /** Asks for a name and makes a new tab, which then opens. */
    fun askNewTab(onCreated: ((String) -> Unit)? = null) {
        askName(R.string.tab_add, "") { name ->
            if (name.isBlank()) return@askName
            var createdId = ""
            TabsStore.update(activity.config) { state ->
                TabsEdit.add(state, name).let { (next, id) ->
                    createdId = id
                    next
                }
            }
            actions.onChanged(createdId)
            onCreated?.invoke(createdId)
        }
    }

    private fun askName(@StringRes title: Int, initial: String, done: (String) -> Unit) {
        val binding = DialogTabNameBinding.inflate(activity.layoutInflater)
        binding.tabNameInput.setText(initial)
        activity.getAlertDialogBuilder()
            .setPositiveButton(org.fossify.commons.R.string.ok, null)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(binding.root, this, title) { dialog ->
                    dialog.showKeyboard(binding.tabNameInput)
                    dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                        done(binding.tabNameInput.text.toString())
                        dialog.dismiss()
                    }
                }
            }
    }

    private fun string(@StringRes id: Int) = activity.getString(id)

    /** A small list drawn by hand so its colors follow the app's theme, light or dark. */
    private fun popup(anchor: View, entries: List<Entry>) {
        val density = activity.resources.displayMetrics.density
        val textColor = activity.getProperTextColor()
        val window = ListPopupWindow(activity)
        window.anchorView = anchor
        window.width = (MENU_WIDTH_DP * density).toInt()
        window.isModal = true
        window.setBackgroundDrawable(
            GradientDrawable().apply {
                setColor(activity.getProperBackgroundColor())
                cornerRadius = MENU_RADIUS_DP * density
            }
        )
        window.setAdapter(object : ArrayAdapter<Entry>(activity, 0, entries) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = (convertView as? TextView) ?: TextView(activity).apply {
                    val pad = (ROW_PADDING_DP * density).toInt()
                    setPadding(pad, pad, pad, pad)
                    textSize = ROW_TEXT_SP
                }
                row.text = getItem(position)?.label
                row.setTextColor(textColor)
                return row
            }
        })
        window.setOnItemClickListener { _, _, position, _ ->
            window.dismiss()
            entries[position].run()
        }
        window.show()
    }

    private companion object {
        const val MENU_WIDTH_DP = 260
        const val MENU_RADIUS_DP = 12f
        const val ROW_PADDING_DP = 14
        const val ROW_TEXT_SP = 16f
    }
}
