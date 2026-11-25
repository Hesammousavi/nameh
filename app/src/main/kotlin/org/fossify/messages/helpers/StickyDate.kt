package org.fossify.messages.helpers

import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.fossify.messages.models.Message
import org.fossify.messages.models.ThreadItem

/**
 * A small date pill at the top of the conversation that follows the scroll, as in Telegram: it says which day the
 * messages at the top belong to, and fades out shortly after the scrolling stops.
 */
class StickyDate(
    private val pill: TextView,
    private val list: RecyclerView,
    private val items: () -> List<Any>,
) {
    private val hide = Runnable { pill.animate().alpha(0f).setDuration(FADE_MS).start() }

    fun attach() {
        pill.alpha = 0f
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy != 0) update()
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    pill.removeCallbacks(hide)
                    pill.postDelayed(hide, HIDE_DELAY_MS)
                }
            }
        })
    }

    private fun update() {
        val first = (list.layoutManager as? LinearLayoutManager)?.findFirstVisibleItemPosition() ?: return
        val seconds = dateAt(items(), first) ?: return
        pill.text = (seconds * MS_PER_SECOND).formatDayLabel(pill.context)
        pill.removeCallbacks(hide)
        pill.animate().cancel()
        pill.alpha = 1f
        pill.visibility = View.VISIBLE
    }

    /** The date (seconds) of the item at [position], or of the closest message around it. */
    private fun dateAt(all: List<Any>, position: Int): Long? {
        if (position < 0 || position >= all.size) return null
        val candidates = (position downTo 0).asSequence() + (position + 1 until all.size).asSequence()
        return candidates.mapNotNull { index ->
            when (val item = all[index]) {
                is Message -> item.date.toLong()
                is ThreadItem.ThreadDateTime -> item.date.toLong()
                else -> null
            }
        }.firstOrNull()
    }

    private companion object {
        const val HIDE_DELAY_MS = 1200L
        const val FADE_MS = 250L
        const val MS_PER_SECOND = 1000L
    }
}
