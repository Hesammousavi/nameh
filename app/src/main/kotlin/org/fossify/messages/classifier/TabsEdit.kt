package org.fossify.messages.classifier

/** The changes the user can make to the tabs. Every function returns the new state and leaves the old one alone. */
object TabsEdit {

    /** Adds a tab at the end. Returns the new state and the id of the new tab. */
    fun add(state: TabsState, title: String): Pair<TabsState, String> {
        val id = TabsModel.CUSTOM_PREFIX + state.nextId
        val tab = TabDef(id, title.trim().take(TabsModel.MAX_TITLE_LENGTH))
        return state.copy(tabs = state.tabs + tab, nextId = state.nextId + 1) to id
    }

    /** A blank title brings back the built-in name. */
    fun rename(state: TabsState, id: String, title: String): TabsState {
        val clean = title.trim().take(TabsModel.MAX_TITLE_LENGTH).ifEmpty { null }
        // a tab the user made has no built-in name to fall back to
        if (clean == null && !TabsModel.isBuiltin(id)) return state
        return state.copy(tabs = state.tabs.map { if (it.id == id) it.copy(title = clean) else it })
    }

    /** Moves a tab one place earlier ([delta] = -1) or later (+1) in the order. */
    fun move(state: TabsState, id: String, delta: Int): TabsState {
        val from = state.tabs.indexOfFirst { it.id == id }
        val to = from + delta
        if (from < 0 || to !in state.tabs.indices) return state
        val list = state.tabs.toMutableList()
        list.add(to, list.removeAt(from))
        return state.copy(tabs = list)
    }

    /** Only the tabs the user made can be deleted; the conversations in them stay where they were. */
    fun delete(state: TabsState, id: String): TabsState {
        if (TabsModel.isBuiltin(id)) return state
        return state.copy(
            tabs = state.tabs.filterNot { it.id == id },
            startTabId = if (state.startTabId == id) TabsModel.PERSONAL else state.startTabId,
            members = state.members - id
        )
    }

    fun toggleMute(state: TabsState, id: String): TabsState {
        return state.copy(tabs = state.tabs.map { if (it.id == id) it.copy(muted = !it.muted) else it })
    }

    /** Pins a tab as the one the app opens on, or lets go of it (back to Personal). */
    fun toggleStart(state: TabsState, id: String): TabsState {
        return state.copy(startTabId = if (state.startTabId == id) TabsModel.PERSONAL else id)
    }

    fun addMembers(state: TabsState, id: String, threadIds: Collection<Long>): TabsState {
        if (state.find(id) == null || TabsModel.isBuiltin(id)) return state
        val merged = ((state.members[id] ?: emptyList()) + threadIds).distinct()
        return state.copy(members = state.members + (id to merged))
    }

    fun removeMembers(state: TabsState, id: String, threadIds: Collection<Long>): TabsState {
        val left = (state.members[id] ?: return state).filterNot { it in threadIds }
        return state.copy(members = state.members + (id to left))
    }
}
