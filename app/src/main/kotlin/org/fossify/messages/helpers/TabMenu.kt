package org.fossify.messages.helpers

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListPopupWindow
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.showKeyboard
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.classifier.TabDef
import org.fossify.messages.classifier.TabsEdit
import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.classifier.TabsState
import org.fossify.messages.classifier.find
import org.fossify.messages.classifier.removedBuiltins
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
 * the app opens on, delete it (any tab but All), and add a tab (a deleted built-in one, or a new one).
 */
class TabMenu(private val activity: SimpleActivity, private val actions: TabMenuActions) {

    private class Entry(val label: String, @DrawableRes val icon: Int, val run: () -> Unit)

    fun show(tabId: String, anchor: View) {
        val state = TabsStore.get(activity.config)
        val index = state.tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return
        val muted = state.tabs[index].muted
        val unreadOnly = tabId in activity.config.unreadOnlyTabs
        val isStart = state.startTabId == tabId
        val entries = buildList {
            add(entry(R.string.tab_reorder, R.drawable.ic_nameh_reorder) { reorder() })
            add(entry(R.string.tab_rename, R.drawable.ic_nameh_edit) { askRename(tabId) })
            add(
                entry(
                    if (muted) R.string.tab_unmute else R.string.tab_mute,
                    if (muted) R.drawable.ic_nameh_bell else R.drawable.ic_nameh_bell_off
                ) { change(selected = null) { TabsEdit.toggleMute(it, tabId) } }
            )
            add(entry(R.string.tab_mark_all_read, R.drawable.ic_nameh_done_all) { actions.onMarkAllRead(tabId) })
            add(
                entry(
                    if (unreadOnly) R.string.tab_show_all_messages else R.string.tab_show_unread,
                    if (unreadOnly) R.drawable.ic_nameh_list else R.drawable.ic_nameh_unread
                ) { actions.onToggleUnreadOnly(tabId) }
            )
            if (tabId == TabsModel.PROMO) {
                val hidden = activity.config.hidePromoInAll
                add(
                    entry(
                        if (hidden) R.string.tab_promo_show_in_all else R.string.tab_promo_hide_from_all,
                        if (hidden) R.drawable.ic_nameh_list else R.drawable.ic_nameh_tag_off
                    ) {
                        activity.config.hidePromoInAll = !hidden
                        // choosing it here counts as answering the card in the All tab
                        activity.config.promoPromptAnswered = true
                        actions.onChanged(null)
                    }
                )
            }
            add(
                entry(
                    if (isStart) R.string.tab_unpin_start else R.string.tab_pin_start,
                    if (isStart) R.drawable.ic_unpin_vector else R.drawable.ic_pin_vector
                ) { change(selected = null) { TabsEdit.toggleStart(it, tabId) } }
            )
            if (TabsModel.canDelete(tabId)) {
                add(entry(R.string.tab_delete, org.fossify.commons.R.drawable.ic_delete_vector) { askDelete(tabId) })
            }
            add(entry(R.string.tab_add, org.fossify.commons.R.drawable.ic_plus_vector) { addTab(anchor) })
        }
        popup(anchor, entries)
    }

    /** Offers the built-in tabs taken away, next to a brand new tab; with none taken away, just asks a name. */
    private fun addTab(anchor: View) {
        val state = TabsStore.get(activity.config)
        val removed = state.removedBuiltins()
        if (removed.isEmpty()) {
            askNewTab()
            return
        }
        val entries = removed.map { id ->
            val title = TabTitles.of(activity, TabDef(id))
            Entry(title, TabTitles.iconOf(id)) { change(selected = id) { TabsEdit.restore(it, id) } }
        } + entry(R.string.tab_new_option, org.fossify.commons.R.drawable.ic_plus_vector) { askNewTab() }
        popup(anchor, entries)
    }

    private fun entry(@StringRes label: Int, @DrawableRes icon: Int, run: () -> Unit) =
        Entry(activity.getString(label), icon, run)

    private fun reorder() {
        TabReorderDialog(activity) { actions.onChanged(null) }.show()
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
        val name = TabTitles.of(activity, state.find(tabId) ?: return)
        ConfirmationDialog(activity, activity.getString(R.string.tab_delete_confirm, name)) {
            change(selected = null) { TabsEdit.delete(it, tabId) }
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
                val item = getItem(position)
                val icon = item?.let { ContextCompat.getDrawable(activity, it.icon) }
                MenuRows.bind(row, item?.label, icon, textColor)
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
