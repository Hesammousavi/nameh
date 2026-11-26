package org.fossify.messages.helpers

import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.classifier.TabsState

/** Loads and saves the user's tab arrangement. The rules themselves live in [TabsModel]. */
object TabsStore {
    fun get(config: Config): TabsState = TabsModel.decode(config.tabsJson)

    fun save(config: Config, state: TabsState) {
        config.tabsJson = TabsModel.encode(state)
    }

    /** Applies [change] to the saved state, saves the result and returns it. */
    fun update(config: Config, change: (TabsState) -> TabsState): TabsState {
        val next = TabsModel.normalized(change(get(config)))
        save(config, next)
        return next
    }
}
