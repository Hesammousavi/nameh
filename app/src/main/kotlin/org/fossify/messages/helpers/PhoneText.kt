package org.fossify.messages.helpers

import android.view.View
import android.widget.TextView

/**
 * Phone numbers inside right-to-left screens. A number such as "+98 912 000 0000" is read left to right, but in a
 * right-to-left paragraph the "+" jumps to the far end. These helpers keep the number in its own reading order while
 * leaving names and sentences untouched.
 */
object PhoneText {
    private val NUMBER = Regex("^[+\\d][\\d\\s\\-().]*$")
    private const val LRE = '‪'
    private const val PDF = '‬'

    fun looksLikeNumber(text: String) = NUMBER.matches(text.trim())

    /** For places that only take a string (toolbar title, notification): embeds a number as left-to-right text. */
    fun isolate(text: String): String = if (looksLikeNumber(text)) "$LRE$text$PDF" else text

    /**
     * Sets [text] on [view]. A number is laid out left to right, other text by its own script, and in both cases it
     * stays aligned to the start side of the screen: an English name in a right-to-left list is not pushed left.
     */
    fun setOn(view: TextView, text: String) {
        view.text = text
        view.textDirection = if (looksLikeNumber(text)) View.TEXT_DIRECTION_LTR else View.TEXT_DIRECTION_INHERIT
        alignToStart(view)
    }

    fun alignToStart(view: TextView) {
        view.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }
}
