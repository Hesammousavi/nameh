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

/** One number per calendar day (year * 1000 + day of year), to tell whether two messages are on the same day. */
fun dayKeyOf(seconds: Int): Int {
    val calendar = Calendar.getInstance().apply { timeInMillis = seconds * MILLIS_PER_SECOND }
    return calendar.get(Calendar.YEAR) * DAY_KEY_YEAR_FACTOR + calendar.get(Calendar.DAY_OF_YEAR)
}

private const val MILLIS_PER_SECOND = 1000L
private const val DAY_KEY_YEAR_FACTOR = 1000

/** "Today", "Yesterday" or the date (Jalali when the language is Persian), for the day headers of a conversation. */
fun Long.formatDayLabel(context: Context): String {
    val day = dayKeyOf((this / MILLIS_PER_SECOND).toInt())
    val now = Calendar.getInstance()
    val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when (day) {
        now.get(Calendar.YEAR) * DAY_KEY_YEAR_FACTOR + now.get(Calendar.DAY_OF_YEAR) ->
            context.getString(org.fossify.messages.R.string.day_today)

        yesterday.get(Calendar.YEAR) * DAY_KEY_YEAR_FACTOR + yesterday.get(Calendar.DAY_OF_YEAR) ->
            context.getString(org.fossify.messages.R.string.day_yesterday)

        else -> formatDateOrTimeLocalized(context, hideTimeOnOtherDays = true, showCurrentYear = false)
    }
}

/** Which calendar dates are written in. [AUTO] follows the language: Jalali for Persian, Gregorian otherwise. */
object CalendarType {
    const val AUTO = 0
    const val JALALI = 1
    const val GREGORIAN = 2

    fun isJalali(type: Int, languageIsPersian: Boolean): Boolean = when (type) {
        JALALI -> true
        GREGORIAN -> false
        else -> languageIsPersian
    }

    fun isJalali(context: Context): Boolean =
        isJalali(context.config.calendarType, Locale.getDefault().language == "fa")

    /** The locale that writes Jalali dates in the app language (Persian names and digits for Persian). */
    fun jalaliLocale(): ULocale = if (Locale.getDefault().language == "fa") {
        PERSIAN_LOCALE
    } else {
        ULocale.getDefault().setKeywordValue("calendar", "persian")
    }
}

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
    val jalali = CalendarType.isJalali(context)
    if (!isPersian && !jalali && context.config.timeDisplay == TimeDisplay.AUTO) {
        return formatDateOrTime(context, hideTimeOnOtherDays, showCurrentYear)
    }

    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = this@formatDateOrTimeLocalized }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val time = TimeDisplay.format(context, this)
    if (sameDay) return time

    val day = if (jalali) {
        // The Jalali year differs from the Gregorian one, so compare it with the Persian calendar.
        val locale = CalendarType.jalaliLocale()
        val date = Date(this)
        val year = SimpleDateFormat("y", locale)
        val sameYear = year.format(date) == year.format(now.time)
        SimpleDateFormat(if (sameYear && !showCurrentYear) "d MMMM" else "d MMMM y", locale).format(date)
    } else {
        formatDateOrTime(context, hideTimeOnOtherDays = true, showCurrentYear = showCurrentYear)
    }
    return if (hideTimeOnOtherDays) day else "$day، $time"
}
