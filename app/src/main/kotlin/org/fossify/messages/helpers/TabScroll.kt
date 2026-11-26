package org.fossify.messages.helpers

import com.google.android.material.tabs.TabLayout

/**
 * With more tabs than fit, the tab bar scrolls. The bar's own scrolling can leave the first or last tab partly outside
 * the frame (and stay that way), so once it has settled this puts the chosen tab fully back in view.
 */
object TabScroll {
    private const val SETTLE_MS = 350L

    fun keepInView(tabs: TabLayout, tab: TabLayout.Tab) {
        if (tabs.tabMode != TabLayout.MODE_SCROLLABLE) return
        tabs.postDelayed({ scrollIntoView(tabs, tab) }, SETTLE_MS)
    }

    private fun scrollIntoView(tabs: TabLayout, tab: TabLayout.Tab) {
        if (!tab.isSelected || !tabs.isAttachedToWindow) return
        // measured on screen, so it holds whichever way the bar runs (left to right or right to left)
        val barAt = IntArray(2).also { tabs.getLocationOnScreen(it) }
        val tabAt = IntArray(2).also { tab.view.getLocationOnScreen(it) }
        val pad = tabs.paddingLeft
        val overLeft = barAt[0] + pad - tabAt[0]
        val overRight = tabAt[0] + tab.view.width - (barAt[0] + tabs.width - pad)
        val shift = when {
            overLeft > 0 -> -overLeft
            overRight > 0 -> overRight
            else -> 0
        }
        if (shift != 0) tabs.smoothScrollBy(shift, 0)
    }
}
