package org.fossify.messages.helpers

import com.google.android.material.tabs.TabLayout
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.classifier.isMember
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.markThreadMessagesRead
import org.fossify.messages.models.Conversation

/** What the conversation list's selection bar needs to know about tabs. */
class TabHooks(
    val currentTabId: () -> String,
    val addToTab: (List<Conversation>) -> Unit,
    val removeFromTab: (List<Conversation>) -> Unit,
)

/**
 * The tabs of the main screen as a whole: builds them from what the user arranged, keeps the selection, works out
 * what a tab shows and its unread count, and carries out the actions of the long-press menu.
 */
class MainTabs(
    private val activity: SimpleActivity,
    layout: TabLayout,
    private val categorized: () -> List<Conversation>,
    private val render: () -> Unit,
    private val onSlide: (towardsEnd: Boolean) -> Unit,
) {
    private var shownIndex = -1

    private val config get() = activity.config
    private val selectedId get() = view.selected()

    private val menu = TabMenu(
        activity,
        TabMenuActions(
            onChanged = { selected -> rebuild(selected) },
            onToggleUnreadOnly = { id -> toggleUnreadOnly(id) },
            onMarkAllRead = { id -> markRead(id) }
        )
    )

    val view: CategoryTabs = CategoryTabs(
        context = activity,
        tabs = layout,
        onSelectionChanged = { id ->
            config.selectedTab = id
            // "only unread" belongs to the tab it was turned on in; it never follows the user to another tab
            config.unreadOnlyTabs = emptySet()
            render()
            val index = view.selectedIndex
            if (shownIndex >= 0 && index != shownIndex) onSlide(index > shownIndex)
            shownIndex = index
        },
        // tapping the open tab again shows only its unread conversations; tapping once more shows all
        onReselected = { id -> toggleUnreadOnly(id) },
        onLongPress = { id, anchor -> menu.show(id, anchor) }
    )

    private val membership = TabMembershipUi(activity, menu) {
        refreshCounts()
        render()
    }

    val hooks = TabHooks(
        currentTabId = { view.selected() },
        addToTab = { conversations -> membership.chooseTab(conversations) },
        removeFromTab = { conversations -> membership.removeFrom(view.selected(), conversations) }
    )

    /** A fresh start opens the tab the user pinned; later calls keep the tab that is open. */
    fun setup(freshStart: Boolean) {
        val state = TabsStore.get(config)
        if (freshStart) config.unreadOnlyTabs = emptySet()
        val wanted = if (freshStart) state.startTabId else config.selectedTab
        val initial = if (state.tabs.any { it.id == wanted }) wanted else state.startTabId
        config.selectedTab = initial
        view.setup(state, initial)
        shownIndex = view.selectedIndex
    }

    /** The conversations the open tab shows (all of them when sorting into tabs is switched off). */
    fun visibleConversations(): List<Conversation> {
        val all = categorized()
        return if (config.categoriesEnabled) conversationsOf(selectedId, all) else all
    }

    /** What an empty list says: a tab the user made explains how to fill it, the others say [default]. */
    fun placeholderText(default: String): String {
        val custom = config.categoriesEnabled && !TabsModel.isBuiltin(selectedId)
        return if (custom) activity.getString(R.string.tab_empty_hint) else default
    }

    /** Which key the "unread only" setting uses for the list on screen. */
    fun listKey(): String = if (config.categoriesEnabled) selectedId else TabsModel.ALL

    fun syncFilterIcons() {
        val ids = TabsStore.get(config).tabs.map { it.id }.toSet()
        view.setFilterActive(config.unreadOnlyTabs.filter { it in ids }.toSet())
    }

    fun refreshCounts() {
        ensureBackgroundThread {
            val counts = ConversationCategorizer.unreadMessagesByTab(activity, TabsStore.get(config))
            activity.runOnUiThread { view.setCounts(counts) }
        }
    }

    private fun conversationsOf(id: String, all: List<Conversation>): List<Conversation> {
        val state = TabsStore.get(config)
        return when {
            id == TabsModel.ALL -> ConversationCategorizer.withoutPromo(all, config.hidePromoInAll)
            TabsModel.isBuiltin(id) -> ConversationCategorizer.inCategory(all, TabsModel.categoryOf(id))
            else -> all.filter { state.isMember(id, it.threadId) }
        }
    }

    private fun toggleUnreadOnly(id: String) {
        config.unreadOnlyTabs = config.unreadOnlyTabs.let { if (id in it) it - id else it + id }
        render()
    }

    /** Rebuilds the tabs after the user changed them, opening [selected] or else the tab that was open. */
    private fun rebuild(selected: String?) {
        val state = TabsStore.get(config)
        val target = listOfNotNull(selected, view.selected()).firstOrNull { id -> state.tabs.any { it.id == id } }
            ?: state.startTabId
        config.selectedTab = target
        view.setup(state, target)
        shownIndex = view.selectedIndex
        render()
        refreshCounts()
    }

    private fun markRead(id: String) {
        val unread = conversationsOf(id, categorized()).filter { !it.read }
        ensureBackgroundThread {
            unread.forEach { activity.markThreadMessagesRead(it.threadId) }
            refreshConversations()
            activity.runOnUiThread { activity.toast(R.string.tab_marked_read) }
        }
    }
}
