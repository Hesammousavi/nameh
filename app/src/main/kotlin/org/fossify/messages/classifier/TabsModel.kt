package org.fossify.messages.classifier

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One tab above the conversation list. A null [title] means "use the built-in name of this tab". */
@Serializable
data class TabDef(
    val id: String,
    val title: String? = null,
    val muted: Boolean = false,
)

/**
 * Everything the user arranged about the tabs: which tabs exist and in what order, which one opens at start,
 * and which conversations were put in the tabs they made themselves.
 */
@Serializable
data class TabsState(
    val tabs: List<TabDef> = TabsModel.defaultTabs(),
    @SerialName("start") val startTabId: String = TabsModel.PERSONAL,
    val members: Map<String, List<Long>> = emptyMap(),
    @SerialName("next") val nextId: Int = 1,
)

/**
 * Pure rules for the tabs. Built-in tabs keep the ids of what they show ([SmsCategory.id], with "0" for All), so the
 * same id also names the tab in the "unread only" setting. Tabs made by the user are "c1", "c2", ...
 */
object TabsModel {
    const val ALL = "0"
    const val PERSONAL = "1"
    const val SERVICE = "2"
    const val PROMO = "3"
    const val CUSTOM_PREFIX = "c"
    const val MAX_TITLE_LENGTH = 24

    private val json = Json { ignoreUnknownKeys = true }

    fun defaultTabs() = listOf(ALL, PERSONAL, SERVICE, PROMO).map { TabDef(it) }

    fun isBuiltin(id: String) = id == ALL || id == PERSONAL || id == SERVICE || id == PROMO

    /** The category a built-in tab shows. null for All and for the tabs the user made. */
    fun categoryOf(id: String): SmsCategory? = when (id) {
        PERSONAL -> SmsCategory.PERSONAL
        SERVICE -> SmsCategory.SERVICE
        PROMO -> SmsCategory.PROMO
        else -> null
    }

    fun tabFor(category: SmsCategory): String = when (category) {
        SmsCategory.SERVICE -> SERVICE
        SmsCategory.PROMO -> PROMO
        else -> PERSONAL
    }

    /**
     * True when new messages of this conversation should not alert: its category's tab is muted, or it sits in a
     * muted tab the user made. A conversation with no category yet counts as Personal.
     */
    fun isMuted(state: TabsState, threadId: Long, category: SmsCategory): Boolean {
        val categoryTab = tabFor(category)
        return state.tabs.any { tab ->
            tab.muted && (tab.id == categoryTab || (!isBuiltin(tab.id) && state.isMember(tab.id, threadId)))
        }
    }

    /** Every tab except All can be taken away; All stays so that every conversation can always be reached. */
    fun canDelete(id: String) = id != ALL

    /** Makes a stored state safe to use: the All tab is always there and the start tab exists. */
    fun normalized(state: TabsState): TabsState {
        val unique = state.tabs.distinctBy { it.id }
        val tabs = if (unique.any { it.id == ALL }) unique else listOf(TabDef(ALL)) + unique
        val start = if (tabs.any { it.id == state.startTabId }) state.startTabId else tabs.fallbackStart()
        return state.copy(tabs = tabs, startTabId = start)
    }

    fun encode(state: TabsState): String = json.encodeToString(TabsState.serializer(), state)

    /** Reads a stored state; anything unreadable falls back to the default tabs instead of crashing the app. */
    fun decode(text: String?): TabsState {
        if (text.isNullOrBlank()) return TabsState()
        return runCatching { normalized(json.decodeFromString(TabsState.serializer(), text)) }
            .getOrDefault(TabsState())
    }
}

/** The built-in tabs the user took away and can bring back. */
fun TabsState.removedBuiltins(): List<String> {
    val present = tabs.map { it.id }.toSet()
    return listOf(TabsModel.PERSONAL, TabsModel.SERVICE, TabsModel.PROMO).filter { it !in present }
}

/** The tab to open when the pinned one is gone: Personal if it is still there, else All. */
fun List<TabDef>.fallbackStart(): String =
    if (any { it.id == TabsModel.PERSONAL }) TabsModel.PERSONAL else TabsModel.ALL

fun TabsState.find(id: String): TabDef? = tabs.firstOrNull { it.id == id }

/** The tabs the user made, in their order. */
fun TabsState.customTabs(): List<TabDef> = tabs.filter { !TabsModel.isBuiltin(it.id) }

fun TabsState.isMember(id: String, threadId: Long): Boolean = members[id]?.contains(threadId) == true
