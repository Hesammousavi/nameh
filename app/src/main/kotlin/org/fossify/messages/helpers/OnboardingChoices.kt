package org.fossify.messages.helpers

import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.getContrastColor
import org.fossify.messages.R
import org.fossify.messages.extensions.config
import java.util.Date
import java.util.Locale

/**
 * The language and calendar lists of the first onboarding screen: three rows each, with an icon tile, a title, an
 * example line and a tick on the chosen one. Language: Persian, English, or the phone's own. Calendar: Jalali,
 * Gregorian, or automatic (follows the language).
 */
class OnboardingChoices(
    private val activity: AppCompatActivity,
    private val languageList: ViewGroup,
    private val calendarList: ViewGroup,
) {
    private enum class Lang { DEFAULT, FA, EN }

    private class Row(
        val title: String,
        val subtitle: String,
        val glyph: String?,
        val icon: Int?,
        val selected: Boolean,
        val onClick: () -> Unit,
    )

    fun render(primary: Int, text: Int) {
        fill(languageList, languageRows(), primary, text)
        fill(calendarList, calendarRows(), primary, text)
    }

    private fun currentLanguage(): Lang {
        val locales = AppCompatDelegate.getApplicationLocales()
        return when {
            locales.isEmpty -> Lang.DEFAULT
            locales[0]?.language == "fa" -> Lang.FA
            else -> Lang.EN
        }
    }

    private fun languageRows(): List<Row> {
        val current = currentLanguage()
        val phone = Resources.getSystem().configuration.locales[0]
        return listOf(
            Row("فارسی", "Persian", "ف", null, current == Lang.FA) { setLanguage(Lang.FA) },
            Row("English", "انگلیسی", "A", null, current == Lang.EN) { setLanguage(Lang.EN) },
            Row(
                activity.getString(R.string.onboarding_phone_default),
                phone.getDisplayLanguage(phone),
                null,
                R.drawable.ic_nameh_smartphone,
                current == Lang.DEFAULT
            ) { setLanguage(Lang.DEFAULT) },
        )
    }

    private fun calendarRows(): List<Row> {
        val type = activity.config.calendarType
        val now = Date()
        val jalali = SimpleDateFormat(SAMPLE_PATTERN, CalendarType.jalaliLocale()).format(now)
        val gregorian = SimpleDateFormat(
            SAMPLE_PATTERN, ULocale.getDefault().setKeywordValue("calendar", "gregorian")
        ).format(now)
        return listOf(
            Row(
                activity.getString(R.string.calendar_jalali), jalali, null,
                R.drawable.ic_calendar_month_vector, type == CalendarType.JALALI
            ) { setCalendar(CalendarType.JALALI) },
            Row(
                activity.getString(R.string.calendar_gregorian), gregorian, null,
                R.drawable.ic_calendar_month_vector, type == CalendarType.GREGORIAN
            ) { setCalendar(CalendarType.GREGORIAN) },
            Row(
                activity.getString(R.string.calendar_auto_short),
                activity.getString(R.string.calendar_follows_language), null,
                R.drawable.ic_nameh_language, type == CalendarType.AUTO
            ) { setCalendar(CalendarType.AUTO) },
        )
    }

    /** Changing the language rebuilds the screen in it (the step is kept by the activity). */
    private fun setLanguage(lang: Lang) {
        if (lang == currentLanguage()) return
        val locales = when (lang) {
            Lang.DEFAULT -> LocaleListCompat.getEmptyLocaleList()
            Lang.FA -> LocaleListCompat.forLanguageTags("fa")
            Lang.EN -> LocaleListCompat.forLanguageTags("en")
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    private fun setCalendar(type: Int) {
        activity.config.calendarType = type
        render(primaryColor, textColor)
    }

    private var primaryColor = Color.BLACK
    private var textColor = Color.BLACK

    private fun fill(list: ViewGroup, rows: List<Row>, primary: Int, text: Int) {
        primaryColor = primary
        textColor = text
        val density = activity.resources.displayMetrics.density
        list.removeAllViews()
        // one card holds all three rows; the chosen row is tinted inside it
        val inset = (CARD_PADDING_DP * density).toInt()
        list.setPadding(inset, inset, inset, inset)
        list.background = GradientDrawable().apply {
            cornerRadius = CARD_RADIUS_DP * density
            setColor(text.adjustAlpha(CARD_FILL_ALPHA))
            setStroke(density.toInt().coerceAtLeast(1), text.adjustAlpha(CARD_STROKE_ALPHA))
        }
        rows.forEachIndexed { index, row ->
            if (index > 0) list.addView(divider(text, density))
            val view = LayoutInflater.from(activity).inflate(R.layout.item_onboarding_option, list, false)
            view.background = GradientDrawable().apply {
                cornerRadius = ROW_RADIUS_DP * density
                setColor(if (row.selected) primary.adjustAlpha(SELECTED_FILL_ALPHA) else Color.TRANSPARENT)
            }
            val tileBackground = if (row.selected) primary else primary.adjustAlpha(TILE_ALPHA)
            val tileContent = if (row.selected) primary.getContrastColor() else primary
            view.findViewById<View>(R.id.option_tile).background = GradientDrawable().apply {
                cornerRadius = TILE_RADIUS_DP * density
                setColor(tileBackground)
            }
            view.findViewById<ImageView>(R.id.option_icon).apply {
                visibility = if (row.icon != null) View.VISIBLE else View.GONE
                row.icon?.let { setImageResource(it) }
                setColorFilter(tileContent)
            }
            view.findViewById<TextView>(R.id.option_glyph).apply {
                visibility = if (row.glyph != null) View.VISIBLE else View.GONE
                this.text = row.glyph
                setTextColor(tileContent)
            }
            view.findViewById<TextView>(R.id.option_title).apply {
                this.text = row.title
                setTextColor(text)
            }
            view.findViewById<TextView>(R.id.option_subtitle).apply {
                this.text = row.subtitle
                setTextColor(text.adjustAlpha(SUBTITLE_ALPHA))
            }
            view.findViewById<ImageView>(R.id.option_check).apply {
                visibility = if (row.selected) View.VISIBLE else View.INVISIBLE
                setColorFilter(primary)
            }
            view.setOnClickListener { row.onClick() }
            list.addView(view)
        }
    }

    /** A hairline between two rows, starting after the icon tile. */
    private fun divider(text: Int, density: Float): View = View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, density.toInt().coerceAtLeast(1)
        ).apply { marginStart = (DIVIDER_START_DP * density).toInt() }
        setBackgroundColor(text.adjustAlpha(DIVIDER_ALPHA))
    }

    private companion object {
        const val SAMPLE_PATTERN = "d MMMM y"
        const val CARD_RADIUS_DP = 18
        const val CARD_PADDING_DP = 4
        const val CARD_FILL_ALPHA = 0.03f
        const val CARD_STROKE_ALPHA = 0.12f
        const val DIVIDER_START_DP = 64
        const val DIVIDER_ALPHA = 0.08f
        const val ROW_RADIUS_DP = 14
        const val TILE_RADIUS_DP = 10
        const val SELECTED_FILL_ALPHA = 0.10f
        const val TILE_ALPHA = 0.12f
        const val SUBTITLE_ALPHA = 0.6f
    }
}
