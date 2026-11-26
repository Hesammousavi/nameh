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

    /**
     * Takes a tab away (every tab but All); the conversations in it stay where they were. A built-in tab can be brought
     * back with [restore].
     */
    fun delete(state: TabsState, id: String): TabsState {
        if (!TabsModel.canDelete(id)) return state
        val tabs = state.tabs.filterNot { it.id == id }
        return state.copy(
            tabs = tabs,
            startTabId = if (state.startTabId == id) tabs.fallbackStart() else state.startTabId,
            members = state.members - id
        )
    }

    /** Brings back a built-in tab the user took away, at the end. */
    fun restore(state: TabsState, id: String): TabsState {
        if (id !in state.removedBuiltins()) return state
        return state.copy(tabs = state.tabs + TabDef(id))
    }

    fun toggleMute(state: TabsState, id: String): TabsState {
        return state.copy(tabs = state.tabs.map { if (it.id == id) it.copy(muted = !it.muted) else it })
    }

    /** Pins a tab as the one the app opens on, or lets go of it (back to Personal, or All without it). */
    fun toggleStart(state: TabsState, id: String): TabsState {
        return state.copy(startTabId = if (state.startTabId == id) state.tabs.fallbackStart() else id)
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

    /** Puts the tabs in the order of [ids]; a tab missing from the list keeps its place at the end. */
    fun reorder(state: TabsState, ids: List<String>): TabsState {
        val rank = ids.withIndex().associate { it.value to it.index }
        return state.copy(tabs = state.tabs.sortedBy { rank[it.id] ?: Int.MAX_VALUE })
    }
}
