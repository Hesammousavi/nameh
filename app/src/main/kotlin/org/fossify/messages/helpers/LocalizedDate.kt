package org.fossify.messages.helpers

import android.content.Context
import android.icu.text.SimpleDateFormat
import android.icu.util.ULocale
import android.text.format.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import org.fossify.commons.extensions.formatDateOrTime

private val PERSIAN_LOCALE = ULocale("fa_IR@calendar=persian")

/**
 * Same contract as Commons' `formatDateOrTime`, but renders Jalali dates with Persian digits
 * when the device language is Persian. Every other language falls back to Commons.
 */
fun Long.formatDateOrTimeLocalized(
    context: Context,
    hideTimeOnOtherDays: Boolean,
    showCurrentYear: Boolean
): String {
    if (Locale.getDefault().language != "fa") {
        return formatDateOrTime(context, hideTimeOnOtherDays, showCurrentYear)
    }

    val date = Date(this)
    val time = SimpleDateFormat(
        if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm a",
        PERSIAN_LOCALE
    )
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = this@formatDateOrTimeLocalized }

    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    if (sameDay) {
        return time.format(date)
    }

    // The Jalali year differs from the Gregorian one, so compare it with the Persian calendar.
    val year = SimpleDateFormat("y", PERSIAN_LOCALE)
    val sameYear = year.format(date) == year.format(now.time)
    val dayPattern = if (sameYear && !showCurrentYear) "d MMMM" else "d MMMM y"
    val day = SimpleDateFormat(dayPattern, PERSIAN_LOCALE).format(date)

    return if (hideTimeOnOtherDays) day else "$day، ${time.format(date)}"
}
