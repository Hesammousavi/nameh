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
import org.fossify.commons.extensions.getContrastColor
import org.fossify.messages.R
import org.fossify.messages.classifier.SmsCategory

/**
 * The personal / services / promotions switcher above the conversation list. Every conversation lives in exactly
 * one tab (like Gmail's inbox tabs), and each tab carries its own unread count so a new promotion is never
 * invisible. Selected tab is a pill tinted with the theme colour; the count sits inside the tab.
 */
class CategoryTabs(
    private val context: Context,
    private val tabs: TabLayout,
    private val onSelectionChanged: (SmsCategory) -> Unit,
    private val onReselected: (SmsCategory) -> Unit,
) {
    private var primaryColor = Color.BLACK
    private var textColor = Color.BLACK
    private var filtered: Set<SmsCategory> = emptySet()

    fun setup(initial: SmsCategory) {
        tabs.removeAllTabs()
        CATEGORIES.forEach { category ->
            val tab = tabs.newTab().setCustomView(R.layout.item_category_tab)
            tab.tag = category
            tab.customView?.findViewById<TextView>(R.id.category_tab_label)?.setText(labelOf(category))
            tabs.addTab(tab, false)
        }
        // select before the listener exists, so the initial selection does not trigger a reload
        tabs.getTabAt(CATEGORIES.indexOf(initial).coerceAtLeast(0))?.let {
            it.select()
            styleLabel(it, selected = true)
        }
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                styleLabel(tab, selected = true)
                (tab.tag as? SmsCategory)?.let(onSelectionChanged)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = styleLabel(tab, selected = false)
            override fun onTabReselected(tab: TabLayout.Tab) {
                (tab.tag as? SmsCategory)?.let(onReselected)
            }
        })
    }

    fun selected(): SmsCategory {
        return (tabs.getTabAt(tabs.selectedTabPosition)?.tag as? SmsCategory) ?: DEFAULT
    }

    fun select(category: SmsCategory) {
        tabs.getTabAt(CATEGORIES.indexOf(category).coerceAtLeast(0))?.select()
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
                visibility = if ((tab.tag as? SmsCategory) in filtered) View.VISIBLE else View.GONE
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

    /** Unread conversations per category; zero hides the count. */
    fun setCounts(unread: Map<SmsCategory, Int>) {
        val format = NumberFormat.getInstance()
        allTabs().forEach { tab ->
            val category = tab.tag as? SmsCategory
            val count = tab.customView?.findViewById<TextView>(R.id.category_tab_count)
            if (category == null || count == null) return@forEach
            val total = (unread[category] ?: 0) +
                if (category == SmsCategory.PERSONAL) unread[SmsCategory.UNKNOWN] ?: 0 else 0
            count.visibility = if (total > 0) View.VISIBLE else View.GONE
            count.text = if (total > MAX_COUNT) format.format(MAX_COUNT) + "+" else format.format(total)
        }
    }

    private fun styleLabel(tab: TabLayout.Tab, selected: Boolean) {
        val label = tab.customView?.findViewById<TextView>(R.id.category_tab_label) ?: return
        label.typeface = NamehFont.typeface(context, if (selected) Typeface.BOLD else Typeface.NORMAL)
    }

    /** Marks the tabs that show only unread conversations with a small filter icon in the tab. */
    fun setFilterActive(categories: Set<SmsCategory>) {
        if (categories == filtered) return
        filtered = categories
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

    private fun labelOf(category: SmsCategory): Int = when (category) {
        SmsCategory.SERVICE -> R.string.tab_service
        SmsCategory.PROMO -> R.string.tab_promotions
        else -> R.string.tab_personal
    }

    companion object {
        val CATEGORIES = listOf(SmsCategory.PERSONAL, SmsCategory.SERVICE, SmsCategory.PROMO)
        val DEFAULT = SmsCategory.PERSONAL
        private const val MAX_COUNT = 99
        private const val PILL_RADIUS_DP = 18
        private const val PILL_ALPHA = 0.14f
        private const val INACTIVE_TEXT_ALPHA = 0.65f
    }
}
