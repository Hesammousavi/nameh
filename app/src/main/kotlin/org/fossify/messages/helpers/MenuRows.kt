package org.fossify.messages.helpers

import android.graphics.drawable.Drawable
import android.view.Gravity
import android.widget.TextView

/** One row of a hand-drawn menu: the icon at the start, then the label, both in the same color. */
object MenuRows {
    private const val ICON_GAP_DP = 16

    fun bind(row: TextView, label: CharSequence?, icon: Drawable?, color: Int) {
        row.text = label
        row.setTextColor(color)
        row.gravity = Gravity.CENTER_VERTICAL
        row.compoundDrawablePadding = (ICON_GAP_DP * row.resources.displayMetrics.density).toInt()
        val tinted = icon?.mutate()?.also { it.setTint(color) }
        row.setCompoundDrawablesRelativeWithIntrinsicBounds(tinted, null, null, null)
    }
}
