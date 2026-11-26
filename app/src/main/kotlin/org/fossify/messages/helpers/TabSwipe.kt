package org.fossify.messages.helpers

import android.annotation.SuppressLint
import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

/**
 * Swiping the conversation list sideways moves to the neighbouring tab, the way the pages of Telegram's folders work.
 * Scrolling and taps are left alone. In a right-to-left layout the tabs run right to left, so the direction flips.
 * A tab with nothing in it has no list to swipe, so the empty screen around its message listens too.
 */
class TabSwipe(
    private val context: Context,
    private val tabs: CategoryTabs,
    private val isBlocked: () -> Boolean,
) {
    private var attachedTo: RecyclerView? = null

    /** Safe to call again for the same list; the listener is added once. */
    fun attach(list: RecyclerView) {
        if (attachedTo === list) return
        attachedTo = list
        val detector = detectorFor(list)
        list.addOnItemTouchListener(object : RecyclerView.OnItemTouchListener {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                detector.onTouchEvent(e)
                return false
            }

            override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
                detector.onTouchEvent(e)
            }

            override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) = Unit
        })
    }

    /** The area behind the list, which is all that is on screen while a tab is empty. */
    @SuppressLint("ClickableViewAccessibility")
    fun attachToEmptyArea(area: View) {
        val detector = detectorFor(area)
        area.setOnTouchListener { _, event -> detector.onTouchEvent(event) }
    }

    private fun detectorFor(view: View) = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        // taking the touch down lets the rest of the gesture reach us when nothing else on the area wants it
        override fun onDown(e: MotionEvent) = true

        override fun onFling(first: MotionEvent?, last: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            val dx = last.x - (first?.x ?: return false)
            val dy = last.y - first.y
            val horizontal = abs(dx) > abs(dy) * DOMINANCE && abs(dx) > view.width * MIN_TRAVEL
            if (!horizontal || !tabs.isVisible || isBlocked()) return false
            val towardsEnd = (dx < 0) != (view.layoutDirection == View.LAYOUT_DIRECTION_RTL)
            return tabs.selectNeighbour(if (towardsEnd) 1 else -1)
        }
    })

    private companion object {
        /** How much more sideways than up-down a swipe must be, so ordinary scrolling never switches tabs. */
        const val DOMINANCE = 2f

        /** Part of the view's width a swipe must cross. */
        const val MIN_TRAVEL = 0.25f
    }
}
