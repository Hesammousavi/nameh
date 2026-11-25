package org.fossify.messages.helpers

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import org.fossify.commons.helpers.FontHelper
import org.fossify.messages.R

/**
 * Typeface used by views that set their typeface in code.
 *
 * Commons' [FontHelper] returns [Typeface.DEFAULT] unless the user picked a custom font in the
 * Commons settings. In that default case Nameh uses Vazirmatn; a font chosen by the user wins.
 */
object NamehFont {
    fun typeface(context: Context, style: Int = Typeface.NORMAL): Typeface {
        val fromSettings = FontHelper.getTypeface(context)
        val base = if (fromSettings === Typeface.DEFAULT) {
            ResourcesCompat.getFont(context, R.font.vazirmatn) ?: fromSettings
        } else {
            fromSettings
        }
        return Typeface.create(base, style)
    }
}
