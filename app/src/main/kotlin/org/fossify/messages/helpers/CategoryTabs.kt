package org.fossify.messages.helpers

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.google.android.material.tabs.TabLayout
import java.text.NumberFormat
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.messages.R
import org.fossify.messages.classifier.TabDef
import org.fossify.messages.classifier.TabsModel
import org.fossify.messages.classifier.TabsState

/**
 * The tab switcher above the conversation list: Personal / Services / Promotions / All plus the tabs the user made
 * (see [TabsModel]). Each tab carries its own unread count so a new promotion is never invisible. The selected tab is
 * a pill tinted with the theme colour; the count sits inside the tab. A tab is identified by its id string.
 */
class CategoryTabs(
    private val context: Context,
    private val tabs: TabLayout,
    private val onSelectionChanged: (String) -> Unit,
    private val onReselected: (String) -> Unit,
    private val onLongPress: (String, View) -> Unit,
) {
    private var primaryColor = Color.BLACK
    private var textColor = Color.BLACK
    private var filtered: Set<String> = emptySet()
    private var counts: Map<String, Int> = emptyMap()

    /** Builds the tabs from [state] and opens [initial] (or the first tab when it no longer exists). */
    fun setup(state: TabsState, initial: String) {
        tabs.clearOnTabSelectedListeners()
        // up to four tabs share the width evenly; more than that scroll sideways
        tabs.tabMode = if (state.tabs.size <= MAX_FIXED_TABS) TabLayout.MODE_FIXED else TabLayout.MODE_SCROLLABLE
        tabs.tabGravity = TabLayout.GRAVITY_FILL
        tabs.removeAllTabs()
        state.tabs.forEach { def ->
            val tab = tabs.newTab().setCustomView(R.layout.item_category_tab)
            tab.tag = def.id
            tab.customView?.findViewById<TextView>(R.id.category_tab_label)?.text = titleOf(def)
            tabs.addTab(tab, false)
            tab.view.setOnLongClickListener {
                onLongPress(def.id, tab.view)
                true
            }
        }
        // select before the listener exists, so the initial selection does not trigger a reload
        tabs.getTabAt(state.tabs.indexOfFirst { it.id == initial }.coerceAtLeast(0))?.select()
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                styleLabel(tab, selected = true)
                (tab.tag as? String)?.let(onSelectionChanged)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = styleLabel(tab, selected = false)
            override fun onTabReselected(tab: TabLayout.Tab) {
                (tab.tag as? String)?.let(onReselected)
            }
        })
        updateColors(primaryColor, textColor)
        setCounts(counts)
    }

    fun selected(): String {
        return (tabs.getTabAt(tabs.selectedTabPosition)?.tag as? String) ?: TabsModel.PERSONAL
    }

    fun select(id: String) {
        allTabs().firstOrNull { it.tag == id }?.select()
    }

    var isVisible: Boolean
        get() = tabs.visibility == View.VISIBLE
        set(value) {
            tabs.visibility = if (value) View.VISIBLE else View.GONE
        }

    fun updateColors(primary: Int, text: Int) {
        primaryColor = primary
        textColor = text
        allTabs().forEach { tab ->
            val root = tab.customView ?: return@forEach
            root.findViewById<View>(R.id.category_tab_pill).background = pillBackground()
            root.findViewById<ImageView>(R.id.category_tab_filter).apply {
                visibility = if (tab.tag in filtered) View.VISIBLE else View.GONE
                setColorFilter(primary)
            }
            root.findViewById<TextView>(R.id.category_tab_label).setTextColor(
                ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
                    intArrayOf(primary, text.adjustAlpha(INACTIVE_TEXT_ALPHA))
                )
            )
            root.findViewById<TextView>(R.id.category_tab_count).apply {
                setTextColor(BadgeColors.TEXT)
                background?.mutate()?.setTint(BadgeColors.fill(primary))
            }
            styleLabel(tab, selected = tab.isSelected)
        }
    }

    private fun allTabs(): List<TabLayout.Tab> = (0 until tabs.tabCount).mapNotNull { tabs.getTabAt(it) }

    /** Unread messages per tab id; zero hides the count. */
    fun setCounts(unread: Map<String, Int>) {
        counts = unread
        val format = NumberFormat.getInstance()
        allTabs().forEach { tab ->
            val count = tab.customView?.findViewById<TextView>(R.id.category_tab_count) ?: return@forEach
            val total = unread[tab.tag as? String] ?: 0
            count.visibility = if (total > 0) View.VISIBLE else View.GONE
            count.text = if (total > MAX_COUNT) format.format(MAX_COUNT) + "+" else format.format(total)
        }
    }

    private fun styleLabel(tab: TabLayout.Tab, selected: Boolean) {
        val label = tab.customView?.findViewById<TextView>(R.id.category_tab_label) ?: return
        label.typeface = NamehFont.typeface(context, if (selected) Typeface.BOLD else Typeface.NORMAL)
    }

    /** Marks the tabs that show only unread conversations with a small filter icon in the tab. */
    fun setFilterActive(ids: Set<String>) {
        if (ids == filtered) return
        filtered = ids
        updateColors(primaryColor, textColor)
    }

    private fun pillBackground(): StateListDrawable {
        val selectedPill = GradientDrawable().apply {
            cornerRadius = PILL_RADIUS_DP * context.resources.displayMetrics.density
            setColor(primaryColor.adjustAlpha(PILL_ALPHA))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_selected), selectedPill)
            addState(intArrayOf(), GradientDrawable().apply { setColor(Color.TRANSPARENT) })
        }
    }

    /** What the tab says: the name the user gave it, or the built-in name. */
    private fun titleOf(def: TabDef): String {
        def.title?.let { return it }
        return context.getString(
            when (def.id) {
                TabsModel.SERVICE -> R.string.tab_service
                TabsModel.PROMO -> R.string.tab_promotions
                TabsModel.ALL -> R.string.tab_all
                else -> R.string.tab_personal
            }
        )
    }

    companion object {
        private const val MAX_COUNT = 99
        private const val MAX_FIXED_TABS = 4
        private const val PILL_RADIUS_DP = 18
        private const val PILL_ALPHA = 0.14f
        private const val INACTIVE_TEXT_ALPHA = 0.65f
    }
}
