package org.fossify.messages.helpers

import android.graphics.Color
import androidx.core.graphics.ColorUtils

/**
 * Count badges (unread numbers, tab counts, the SIM mark) always carry white text. Commons' getContrastColor turns
 * the text dark grey for mid-light colours, which is how a lighter green primary ends up with an unreadable number.
 * Instead the fill is darkened when it is too light for white text.
 */
object BadgeColors {
    const val TEXT = Color.WHITE
    private const val MAX_FILL_LUMINANCE = 0.35
    private const val DARKEN_BY = 0.35f

    fun fill(primary: Int): Int {
        return if (ColorUtils.calculateLuminance(primary) > MAX_FILL_LUMINANCE) {
            ColorUtils.blendARGB(primary, Color.BLACK, DARKEN_BY)
        } else {
            primary
        }
    }
}
