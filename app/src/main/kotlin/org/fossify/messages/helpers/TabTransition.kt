package org.fossify.messages.helpers

import android.view.View
import android.view.animation.DecelerateInterpolator

/** The slide that shows a tab change: the new tab's list comes in from the side the tab sits on. */
object TabTransition {
    private const val DURATION_MS = 240L
    private const val START_ALPHA = 0.2f

    /** [towardsEnd] is true when the new tab lies after the old one in the tab bar. */
    fun slideIn(list: View, towardsEnd: Boolean) {
        val rtl = list.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val fromRight = towardsEnd != rtl
        list.animate().cancel()
        list.translationX = list.width * if (fromRight) 1f else -1f
        list.alpha = START_ALPHA
        list.animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(DURATION_MS)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }
}
