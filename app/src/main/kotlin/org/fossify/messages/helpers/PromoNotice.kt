package org.fossify.messages.helpers

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.messages.R
import org.fossify.messages.classifier.TabsModel

/**
 * A card between the tabs and the list about [Config.hidePromoInAll].
 *
 * In the All tab it asks once whether promotions should stay out of All (two buttons of equal weight). After the
 * user chose "hide", the Promotions tab carries a one-line reminder with a way back, so a message that was sorted
 * wrongly is never lost without a trace.
 */
class PromoNotice(
    private val root: View,
    private val config: () -> Config,
    private val onChanged: () -> Unit,
) {
    enum class Mode { NONE, ASK, REMIND }

    /** [hasPromo]: at least one conversation is currently sorted as a promotion. */
    fun update(selectedTab: String, hasPromo: Boolean, categoriesOn: Boolean, primary: Int, text: Int) {
        val mode = modeFor(selectedTab, hasPromo, categoriesOn, config().hidePromoInAll, config().promoPromptAnswered)
        if (mode == Mode.NONE) {
            root.visibility = View.GONE
            return
        }
        val density = root.resources.displayMetrics.density
        root.background = GradientDrawable().apply {
            cornerRadius = CORNER_DP * density
            setColor(primary.adjustAlpha(BACKGROUND_ALPHA))
        }
        root.findViewById<TextView>(R.id.promo_notice_text).apply {
            setText(if (mode == Mode.ASK) R.string.promo_notice_ask else R.string.promo_notice_hidden)
            setTextColor(text)
        }
        val first = root.findViewById<TextView>(R.id.promo_notice_first)
        val second = root.findViewById<TextView>(R.id.promo_notice_second)
        if (mode == Mode.ASK) {
            style(first, R.string.promo_notice_hide, primary, density) { choose(hide = true) }
            style(second, R.string.promo_notice_keep, primary, density) { choose(hide = false) }
            second.visibility = View.VISIBLE
        } else {
            style(first, R.string.promo_notice_show, primary, density) { choose(hide = false) }
            second.visibility = View.GONE
        }
        root.visibility = View.VISIBLE
    }

    private fun style(button: TextView, label: Int, primary: Int, density: Float, onClick: () -> Unit) {
        button.setText(label)
        button.setTextColor(primary)
        button.background = GradientDrawable().apply {
            cornerRadius = BUTTON_DP * density
            setColor(Color.TRANSPARENT)
            setStroke((density).toInt().coerceAtLeast(1), primary.adjustAlpha(STROKE_ALPHA))
        }
        button.setOnClickListener { onClick() }
    }

    private fun choose(hide: Boolean) {
        config().hidePromoInAll = hide
        config().promoPromptAnswered = true
        onChanged()
    }

    companion object {
        private const val CORNER_DP = 16
        private const val BUTTON_DP = 14
        private const val BACKGROUND_ALPHA = 0.08f
        private const val STROKE_ALPHA = 0.5f

        /** Which card to show: the question in All, the reminder in Promotions, otherwise none. */
        fun modeFor(
            selectedTab: String,
            hasPromo: Boolean,
            categoriesOn: Boolean,
            hidden: Boolean,
            answered: Boolean,
        ): Mode = when {
            !categoriesOn -> Mode.NONE
            selectedTab == TabsModel.ALL && !answered && !hidden && hasPromo -> Mode.ASK
            selectedTab == TabsModel.PROMO && hidden -> Mode.REMIND
            else -> Mode.NONE
        }
    }
}
