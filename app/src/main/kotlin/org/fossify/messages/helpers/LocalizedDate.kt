package org.fossify.messages.helpers

import android.content.Context
import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import android.text.format.DateFormat
import org.fossify.commons.extensions.formatDateOrTime
import org.fossify.messages.extensions.config
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val PERSIAN_LOCALE = ULocale("fa_IR@calendar=persian")

/** How the time of day is shown, chosen in Settings > Appearance independently of the app language. */
object TimeDisplay {
    const val AUTO = 0
    const val H24_PERSIAN = 1
    const val H24_LATIN = 2
    const val H12_LATIN = 3

    /** "19:54" / "۱۹:۵۴" / "7:54 PM" according to [mode]; [AUTO] follows the language and the device clock. */
    fun format(context: Context, millis: Long, mode: Int = context.config.timeDisplay): String {
        val date = Date(millis)
        return when (mode) {
            H24_PERSIAN -> SimpleDateFormat("H:mm", PERSIAN_LOCALE).format(date)
            H24_LATIN -> SimpleDateFormat("H:mm", ULocale.ENGLISH).format(date)
            H12_LATIN -> SimpleDateFormat("h:mm a", ULocale.ENGLISH).format(date)
            else -> {
                val pattern = if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm a"
                val locale = if (Locale.getDefault().language == "fa") PERSIAN_LOCALE else ULocale.getDefault()
                SimpleDateFormat(pattern, locale).format(date)
            }
        }
    }
}

/**
 * Same contract as Commons' `formatDateOrTime`, but renders Jalali dates with Persian digits when the device
 * language is Persian, and shows the time the way the user chose in Settings.
 */
fun Long.formatDateOrTimeLocalized(
    context: Context,
    hideTimeOnOtherDays: Boolean,
    showCurrentYear: Boolean
): String {
    val isPersian = Locale.getDefault().language == "fa"
    if (!isPersian && context.config.timeDisplay == TimeDisplay.AUTO) {
        return formatDateOrTime(context, hideTimeOnOtherDays, showCurrentYear)
    }

    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = this@formatDateOrTimeLocalized }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val time = TimeDisplay.format(context, this)
    if (sameDay) return time

    val day = if (isPersian) {
        // The Jalali year differs from the Gregorian one, so compare it with the Persian calendar.
        val date = Date(this)
        val year = SimpleDateFormat("y", PERSIAN_LOCALE)
        val sameYear = year.format(date) == year.format(now.time)
        SimpleDateFormat(if (sameYear && !showCurrentYear) "d MMMM" else "d MMMM y", PERSIAN_LOCALE).format(date)
    } else {
        formatDateOrTime(context, hideTimeOnOtherDays = true, showCurrentYear = showCurrentYear)
    }
    return if (hideTimeOnOtherDays) day else "$day، $time"
}
